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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Hardening password (ticket 08a). Due garanzie:
 * <ul>
 *   <li><b>Canarino di classe</b>: la stringa {@code "password"} non compare in <em>nessun</em> body
 *       che serializzi un AppUser/sottotipo — pubblici e autenticati. Prova che {@code WRITE_ONLY}
 *       chiude l'intera superficie, non il singolo endpoint.</li>
 *   <li><b>Encode + login</b>: un account creato via {@code POST /member} (admin) e' persistito come
 *       hash BCrypt e riesce a loggarsi — prova che l'encode precede WRITE_ONLY e che le create admin
 *       non sono piu' funzionalmente rotte.</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PasswordHardeningControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired CoachDao coachDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired CourseDao courseDao;
    @Autowired BreedDao breedDao;

    private static final String PASSWORD = "password123";

    private String adminToken;
    private String memberToken;
    private int memberId;
    private int coachId;
    private int dogId;

    @BeforeEach
    void setUp() throws Exception {
        // MEMBER (proprietario) via register: possiede un cane -> copre /dog e /dog/{id}.
        memberToken = registerAndLogin("member@club.fr");
        memberId = appUserDao.findByEmail("member@club.fr").orElseThrow().getId();

        Coach coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach@club.fr");
        coach.setPassword(passwordEncoder.encode(PASSWORD));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coachDao.save(coach);
        coachId = coach.getId();

        AppUser admin = new AppUser();
        admin.setFirstName("Alice");
        admin.setLastName("Responsable");
        admin.setEmail("admin@club.fr");
        admin.setPassword(passwordEncoder.encode(PASSWORD));
        admin.setRegistrationDate(LocalDate.now());
        admin.setIsAdmin(true);
        appUserDao.save(admin);
        adminToken = login("admin@club.fr");

        // Un corso col coach -> /course/catalogue serializza il coach nel sottografo.
        CourseType adultType = new CourseType();
        adultType.setName("Adulte");
        adultType.setDescription("Cours pour chien adulte");
        adultType.setAgeMin(0);
        adultType.setAgeMax(null);
        courseTypeDao.save(adultType);

        Course course = new Course();
        course.setDate(LocalDate.now().plusMonths(2));
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(1);
        course.setMaxParticipants(8);
        course.setCoach(coach);
        course.setCourseType(adultType);
        courseDao.save(course);

        // Un cane del member -> /dog e /dog/{id} serializzano owner(Member).
        Breed breed = new Breed();
        breed.setName("Labrador");
        int breedId = breedDao.save(breed).getId();
        dogId = createDog(memberToken, breedId);
    }

    // ---- canarino: "password" assente da ogni body che serializza un AppUser ----

    @Test
    void course_catalogue_body_has_no_password() throws Exception {
        assertNoPassword(get("/course/catalogue"));
    }

    @Test
    void coach_endpoints_have_no_password() throws Exception {
        assertNoPassword(get("/coach/list").header("Authorization", "Bearer " + adminToken));
        assertNoPassword(get("/coach/" + coachId).header("Authorization", "Bearer " + adminToken));
    }

    @Test
    void member_endpoints_have_no_password() throws Exception {
        assertNoPassword(get("/member/list").header("Authorization", "Bearer " + adminToken));
        assertNoPassword(get("/member/" + memberId).header("Authorization", "Bearer " + adminToken));
    }

    @Test
    void user_endpoints_have_no_password() throws Exception {
        assertNoPassword(get("/user/list").header("Authorization", "Bearer " + adminToken));
        assertNoPassword(get("/user/" + memberId).header("Authorization", "Bearer " + adminToken));
    }

    @Test
    void dog_endpoints_have_no_password() throws Exception {
        assertNoPassword(get("/dog").header("Authorization", "Bearer " + memberToken));
        assertNoPassword(get("/dog/" + dogId).header("Authorization", "Bearer " + memberToken));
    }

    // ---- GET /course/{id} rimosso: nessun handler GET sul path ----

    @Test
    void course_by_id_get_is_removed() throws Exception {
        // La GET non ha piu' handler; il path /course/{id} resta pero' mappato su PUT/DELETE (admin),
        // quindi una GET produce 405 (Method Not Allowed), non 404. In entrambi i casi la lettura del
        // dettaglio corso (che serializzava reservations sotto view Detail) e' sparita.
        // Autenticato: la sicurezza non corto-circuita (il path non e' piu' sotto il permitAll pubblico,
        // che ora copre solo /catalogue e /list), cosi' il 405 riflette il routing, non l'auth.
        mockMvc.perform(get("/course/1").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isMethodNotAllowed());
    }

    // ---- encode + login: create admin non piu' rotta ----

    @Test
    void member_created_via_admin_is_hashed_and_can_login() throws Exception {
        String email = "created@club.fr";
        String body = """
                {"firstName":"Jean","lastName":"Dupont","email":"%s","password":"%s",
                 "registrationDate":"%s","isAdmin":false,"memberStatus":"ACTIVE"}
                """.formatted(email, PASSWORD, LocalDate.now());

        mockMvc.perform(post("/member")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(content().string(not(containsString("password"))));

        // In DB la password e' un hash BCrypt, non il chiaro.
        AppUser saved = appUserDao.findByEmail(email).orElseThrow();
        assertThat(saved.getPassword()).startsWith("$2a$");
        assertThat(saved.getPassword()).isNotEqualTo(PASSWORD);

        // E l'account puo' loggarsi (il difetto latente e' chiuso).
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    // ---- helper ----

    private void assertNoPassword(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req)
            throws Exception {
        mockMvc.perform(req)
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("password"))));
    }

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
}
