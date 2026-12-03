package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * minParticipants non è nel form: POST e PUT /course senza questo campo devono funzionare.
 * In creazione il server mette un default, in update tiene il valore del DB.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CourseMinParticipantsControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired CoachDao coachDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired CourseDao courseDao;

    private static final String PASSWORD = "password123";

    private String adminToken;
    private Coach coach;
    private CourseType courseType;

    @BeforeEach
    void setUp() throws Exception {
        AppUser admin = new AppUser();
        admin.setFirstName("Alice");
        admin.setLastName("Responsable");
        admin.setEmail("admin@club.fr");
        admin.setPassword(passwordEncoder.encode(PASSWORD));
        admin.setRegistrationDate(LocalDate.now());
        admin.setIsAdmin(true);
        appUserDao.save(admin);
        adminToken = login("admin@club.fr");

        coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach@club.fr");
        coach.setPassword(passwordEncoder.encode(PASSWORD));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coachDao.save(coach);

        courseType = new CourseType();
        courseType.setName("Adulte");
        courseType.setDescription("Cours pour chien adulte");
        courseType.setAgeMin(0);
        courseType.setAgeMax(null);
        courseTypeDao.save(courseType);
    }

    // ---- POST senza minParticipants -> 201 con default ----

    @Test
    void creating_a_course_without_min_participants_succeeds_and_defaults_it() throws Exception {
        String body = """
                {"date":"%s","courseStatus":"OPEN","maxParticipants":8,
                 "startTime":"09:00:00","endTime":"10:00:00","coach":{"id":%d},"courseType":{"id":%d}}
                """.formatted(LocalDate.now().plusDays(10), coach.getId(), courseType.getId());

        MvcResult result = mockMvc.perform(post("/course")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        int id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
        assertThat(courseDao.findById(id).orElseThrow().getMinParticipants()).isEqualTo(1);
    }

    // ---- PUT senza minParticipants -> 200, valore del DB conservato ----

    @Test
    void updating_a_course_without_min_participants_preserves_the_persisted_value() throws Exception {
        Course course = new Course();
        course.setDate(LocalDate.now().plusDays(10));
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(5);
        course.setMaxParticipants(8);
        course.setCoach(coach);
        course.setCourseType(courseType);
        courseDao.save(course);

        // Body come lo manda il frontend, senza minParticipants.
        String body = """
                {"date":"%s","courseStatus":"OPEN","maxParticipants":8,
                 "startTime":"09:00:00","endTime":"10:00:00","coach":{"id":%d}}
                """.formatted(LocalDate.now().plusDays(15), coach.getId());

        mockMvc.perform(put("/course/" + course.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        // Resta 5, il valore salvato.
        assertThat(courseDao.findById(course.getId()).orElseThrow().getMinParticipants()).isEqualTo(5);
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
