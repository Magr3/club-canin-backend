package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.BreedDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Breed;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test dei permessi: le modifiche al catalogo e la gestione utenti sono solo per ADMIN
 * (403 per USER e COACH); catalogo pubblico e prenotazioni del socio funzionano come prima.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RbacControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired CoachDao coachDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired CourseDao courseDao;
    @Autowired BreedDao breedDao;

    private static final String PASSWORD = "password123";

    private String userToken;
    private String coachToken;
    private String adminToken;
    private int userId;
    private Coach coach;
    private CourseType adultType;

    @BeforeEach
    void setUp() throws Exception {
        userToken = registerAndLogin("user@club.fr");
        userId = appUserDao.findByEmail("user@club.fr").orElseThrow().getId();

        // Coach: ROLE_COACH.
        coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach@club.fr");
        coach.setPassword(passwordEncoder.encode(PASSWORD));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coachDao.save(coach);
        coachToken = login("coach@club.fr");

        // Tipo di corso senza limite di età.
        adultType = new CourseType();
        adultType.setName("Adulte");
        adultType.setDescription("Cours pour chien adulte");
        adultType.setAgeMin(0);
        adultType.setAgeMax(null);
        courseTypeDao.save(adultType);

        // Admin: AppUser con isAdmin=true -> ROLE_ADMIN.
        AppUser admin = new AppUser();
        admin.setFirstName("Alice");
        admin.setLastName("Responsable");
        admin.setEmail("admin@club.fr");
        admin.setPassword(passwordEncoder.encode(PASSWORD));
        admin.setRegistrationDate(LocalDate.now());
        admin.setIsAdmin(true);
        appUserDao.save(admin);
        adminToken = login("admin@club.fr");
    }

    // ---- modifiche al catalogo: solo ADMIN ----

    @Test
    void create_course_is_forbidden_for_user() throws Exception {
        mockMvc.perform(post("/course")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(courseBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_course_is_forbidden_for_coach() throws Exception {
        mockMvc.perform(post("/course")
                        .header("Authorization", "Bearer " + coachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(courseBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_course_is_allowed_for_admin() throws Exception {
        mockMvc.perform(post("/course")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(courseBody()))
                .andExpect(status().isCreated());
    }

    @Test
    void create_breed_is_forbidden_for_user_and_allowed_for_admin() throws Exception {
        String body = "{\"name\":\"Berger Australien\"}";

        mockMvc.perform(post("/breed")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/breed")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    // ---- gestione utenti: solo ADMIN ----

    @Test
    void delete_user_is_forbidden_for_user() throws Exception {
        mockMvc.perform(delete("/user/" + userId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void delete_user_is_allowed_for_admin() throws Exception {
        mockMvc.perform(delete("/user/" + userId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void user_list_is_forbidden_for_user_and_coach() throws Exception {
        mockMvc.perform(get("/user/list").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/member/list").header("Authorization", "Bearer " + coachToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/coach/list").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void user_list_is_allowed_for_admin() throws Exception {
        mockMvc.perform(get("/user/list").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    /**
     * Le GET su /acquired-skill sono state tolte: permettevano a qualsiasi socio di vedere
     * le competenze di tutti i cani del club.
     */
    @Test
    void acquired_skill_has_no_open_read_surface_for_user() throws Exception {
        mockMvc.perform(get("/acquired-skill/list").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/acquired-skill/1/1").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isMethodNotAllowed());
    }

    // ---- 403 pulito, non 401 ----

    @Test
    void forbidden_write_returns_403_not_401_and_no_stack_trace() throws Exception {
        mockMvc.perform(post("/course")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(courseBody()))
                .andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("Exception"))));
    }

    // ---- catalogo pubblico e prenotazioni funzionano ancora ----

    @Test
    void catalogue_is_public_and_returns_200_without_token() throws Exception {
        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk());
    }

    @Test
    void owner_can_book_his_dog_returns_201() throws Exception {
        // Un socio prenota il proprio cane su una séance aperta.
        int breedId = createBreed();
        int dogId = createDog(userToken, breedId);
        int courseId = createOpenAdultCourse();

        mockMvc.perform(post("/reservation")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"course\":{\"id\":%d},\"dog\":{\"id\":%d}}".formatted(courseId, dogId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reservationStatus").value("CONFIRMED"));
    }

    // ---- helper ----

    private String registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","email":"%s","password":"%s","phoneNumber":"0612345678"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated());
        return login(email);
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

    private String courseBody() {
        return """
                {"date":"%s","courseStatus":"OPEN","minParticipants":1,"maxParticipants":8,
                 "startTime":"09:00","endTime":"10:00","coach":{"id":%d},"courseType":{"id":%d}}
                """.formatted(LocalDate.now().plusMonths(2), coach.getId(), adultType.getId());
    }

    private int createBreed() {
        Breed breed = new Breed();
        breed.setName("Labrador");
        return breedDao.save(breed).getId();
    }

    private int createDog(String token, int breedId) throws Exception {
        MvcResult result = mockMvc.perform(post("/dog")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Rex","sex":"MALE","dateOfBirth":"2022-01-01","breed":{"id":%d}}
                                """.formatted(breedId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }

    private int createOpenAdultCourse() {
        Course course = new Course();
        course.setDate(LocalDate.now().plusMonths(2));
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(1);
        course.setMaxParticipants(8);
        course.setCoach(coach);
        course.setCourseType(adultType);
        return courseDao.save(course).getId();
    }
}
