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
 * Test d'integrazione del <b>contratto {@code minParticipants} su POST/PUT {@code /course}</b> (bug 38).
 * {@code minParticipants} è un campo non modificabile dall'admin (D7: dichiarato ma mai applicato; il form
 * non lo raccoglie), quindi <b>non</b> è richiesto nel body: chiederlo {@code @NotNull} rifiutava (400) i
 * body reali del FE (creazione, modifica, annullamento séance — 37g/37h). Qui si esercita la
 * bean-validation <b>vera</b> (non mockata come i test Vitest, che avevano mascherato il difetto):
 * <ul>
 *   <li>alla creazione, se assente, il server lo defaulta (colonna NOT NULL);</li>
 *   <li>all'update, il body non lo porta e il server preserva il valore persistito (come {@code courseType}).</li>
 * </ul>
 * Token admin emesso via login; dati creati via DAO nel profilo test (H2), come negli altri test controller.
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

    // ---- POST senza minParticipants → 201, defaultato (colonna NOT NULL) ----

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

    // ---- PUT senza minParticipants → 200, valore persistito preservato (non azzerato, non ridefaultato) ----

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

        // Body senza minParticipants (quello che invia il FE): riprogrammazione mantenendo OPEN.
        String body = """
                {"date":"%s","courseStatus":"OPEN","maxParticipants":8,
                 "startTime":"09:00:00","endTime":"10:00:00","coach":{"id":%d}}
                """.formatted(LocalDate.now().plusDays(15), coach.getId());

        mockMvc.perform(put("/course/" + course.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        // Preservato dal record persistito (5), non nullo né ridefaultato a 1.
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
