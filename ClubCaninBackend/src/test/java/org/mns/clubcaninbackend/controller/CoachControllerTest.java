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
import org.mns.clubcaninbackend.model.CoachStatus;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'integrazione del <b>ciclo di vita del coach</b> (ticket 16). La transizione {@code ACTIVE ->
 * INACTIVE} via {@code PUT /coach/{id}} (unico punto) e' rifiutata (409) se restano seance a venir
 * ({@code course.date >= oggi}, oggi incluso — stesso confine del 15), consentita (204) altrimenti;
 * le seance passate conservano il riferimento al coach (storico intatto). Un coach {@code INACTIVE}
 * non e' assegnabile a una nuova seance ({@code POST}/{@code PUT} course → 422) ma continua ad
 * autenticarsi e a usare la messaggeria (analogo del membre {@code SUSPENDED}, non del {@code BANNED}).
 * Dati creati via DAO nel profilo test (H2); token admin emesso via login, come negli altri test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CoachControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired CoachDao coachDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired CourseDao courseDao;

    private static final String PASSWORD = "password123";

    private String adminToken;
    private CourseType courseType;
    private int coachCounter = 0;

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

        courseType = new CourseType();
        courseType.setName("Adulte");
        courseType.setDescription("Cours pour chien adulte");
        courseType.setAgeMin(0);
        courseType.setAgeMax(null);
        courseTypeDao.save(courseType);
    }

    // ---- disattivazione bloccata da seance a venir (409, stato invariato) ----

    @Test
    void deactivation_is_rejected_409_when_the_coach_has_upcoming_sessions() throws Exception {
        Coach coach = persistCoach(CoachStatus.ACTIVE);
        persistCourse(coach, LocalDate.now().plusDays(10));

        setStatus(coach.getId(), "INACTIVE")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("#" + coach.getId())))
                .andExpect(jsonPath("$.message").value(containsString("séances à venir")));

        // Stato non cambiato: resta ACTIVE.
        assertThat(coachDao.findById(coach.getId()).orElseThrow().getStatus())
                .isEqualTo(CoachStatus.ACTIVE);
    }

    // ---- boundary data: oggi blocca, ieri no ----

    @Test
    void a_session_today_blocks_deactivation_but_yesterday_does_not() throws Exception {
        Coach todayCoach = persistCoach(CoachStatus.ACTIVE);
        persistCourse(todayCoach, LocalDate.now());
        setStatus(todayCoach.getId(), "INACTIVE").andExpect(status().isConflict());

        Coach pastCoach = persistCoach(CoachStatus.ACTIVE);
        persistCourse(pastCoach, LocalDate.now().minusDays(1));
        setStatus(pastCoach.getId(), "INACTIVE").andExpect(status().isNoContent());
        assertThat(coachDao.findById(pastCoach.getId()).orElseThrow().getStatus())
                .isEqualTo(CoachStatus.INACTIVE);
    }

    // ---- disattivazione consentita: nessuna seance / solo passate. Storico intatto ----

    @Test
    void deactivation_is_allowed_204_with_no_sessions() throws Exception {
        Coach coach = persistCoach(CoachStatus.ACTIVE);

        setStatus(coach.getId(), "INACTIVE").andExpect(status().isNoContent());

        assertThat(coachDao.findById(coach.getId()).orElseThrow().getStatus())
                .isEqualTo(CoachStatus.INACTIVE);
    }

    @Test
    void past_sessions_keep_their_coach_after_deactivation() throws Exception {
        Coach coach = persistCoach(CoachStatus.ACTIVE);
        Course past = persistCourse(coach, LocalDate.now().minusDays(30));

        setStatus(coach.getId(), "INACTIVE").andExpect(status().isNoContent());

        // Il coach e' INACTIVE ma la seance passata lo referenzia ancora: storico intatto.
        assertThat(coachDao.findById(coach.getId()).orElseThrow().getStatus())
                .isEqualTo(CoachStatus.INACTIVE);
        assertThat(courseDao.findById(past.getId()).orElseThrow().getCoach().getId())
                .isEqualTo(coach.getId());
    }

    // ---- idempotenza e riattivazione ----

    @Test
    void re_deactivating_an_inactive_coach_is_idempotent() throws Exception {
        Coach coach = persistCoach(CoachStatus.INACTIVE);

        setStatus(coach.getId(), "INACTIVE").andExpect(status().isNoContent());

        assertThat(coachDao.findById(coach.getId()).orElseThrow().getStatus())
                .isEqualTo(CoachStatus.INACTIVE);
    }

    @Test
    void reactivation_makes_the_coach_assignable_again() throws Exception {
        Coach coach = persistCoach(CoachStatus.INACTIVE);

        // INACTIVE -> ACTIVE consentito (204).
        setStatus(coach.getId(), "ACTIVE").andExpect(status().isNoContent());
        assertThat(coachDao.findById(coach.getId()).orElseThrow().getStatus())
                .isEqualTo(CoachStatus.ACTIVE);

        // ...e ora e' assegnabile a una nuova seance.
        createCourseRequest(coach.getId(), LocalDate.now().plusDays(5))
                .andExpect(status().isCreated());
    }

    // ---- guardia di assegnazione: POST /course ----

    @Test
    void assigning_an_inactive_coach_via_post_course_is_rejected_422() throws Exception {
        Coach inactive = persistCoach(CoachStatus.INACTIVE);

        createCourseRequest(inactive.getId(), LocalDate.now().plusDays(5))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(containsString("non assignable")));
    }

    @Test
    void assigning_an_active_coach_via_post_course_is_allowed() throws Exception {
        Coach active = persistCoach(CoachStatus.ACTIVE);

        createCourseRequest(active.getId(), LocalDate.now().plusDays(5))
                .andExpect(status().isCreated());
    }

    // ---- guardia di assegnazione: PUT /course (cambio coach) ----

    @Test
    void changing_a_course_coach_to_an_inactive_one_via_put_is_rejected_422() throws Exception {
        Coach active = persistCoach(CoachStatus.ACTIVE);
        Coach inactive = persistCoach(CoachStatus.INACTIVE);
        Course course = persistCourse(active, LocalDate.now().plusDays(5));

        updateCourseCoach(course.getId(), inactive.getId(), course.getDate())
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(containsString("non assignable")));
    }

    @Test
    void editing_a_past_course_that_keeps_its_now_inactive_coach_is_allowed() throws Exception {
        // Il coach diventa INACTIVE solo senza seance a venir: la seance che lo conserva e' passata.
        Coach coach = persistCoach(CoachStatus.ACTIVE);
        Course past = persistCourse(coach, LocalDate.now().minusDays(10));
        coach.setStatus(CoachStatus.INACTIVE);
        coachDao.save(coach);

        // PUT che NON cambia il coach: la guardia non scatta, l'editing storico passa (200, nessuna
        // cascata perche lo stato resta OPEN — il contratto di PUT /course e 200 per ogni update).
        updateCourseCoach(past.getId(), coach.getId(), past.getDate())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledReservations").value(0));
    }

    // ---- INACTIVE non tocca il canale personale: login + messaggeria ----

    @Test
    void an_inactive_coach_still_authenticates_and_uses_messaging() throws Exception {
        Coach coach = persistCoach(CoachStatus.INACTIVE);

        // isEnabled == true: il login emette un token (INACTIVE != BANNED).
        String coachToken = login(coach.getEmail());

        // La messaggeria (canale personale, «risorse del club» esclude) resta raggiungibile.
        mockMvc.perform(get("/thread").header("Authorization", "Bearer " + coachToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/contacts").header("Authorization", "Bearer " + coachToken))
                .andExpect(status().isOk());
    }

    // ---- comportamento documentato: PUT che OMETTE status vale ACTIVE (riattiva, mai disattiva) ----

    @Test
    void put_omitting_status_reactivates_an_inactive_coach() throws Exception {
        Coach coach = persistCoach(CoachStatus.INACTIVE);

        // Il default di campo (ACTIVE) fa si' che un body SENZA status valga ACTIVE: il coach viene
        // RIATTIVATO (204), non un 400. Rischio asimmetrico e accettato: l'omissione riattiva al
        // piu', mai disattiva — una disattivazione richiede sempre "status":"INACTIVE" esplicito.
        mockMvc.perform(put("/coach/" + coach.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Sophie","lastName":"Martin"}
                                """))
                .andExpect(status().isNoContent());

        assertThat(coachDao.findById(coach.getId()).orElseThrow().getStatus())
                .isEqualTo(CoachStatus.ACTIVE);
    }

    // ---- unicita' dell'email in create: 409, non 500 ----

    /**
     * <b>Il difetto.</b> {@code POST /coach} non verificava l'unicita' dell'email (a differenza di
     * {@code POST /api/auth/register}), quindi la violazione dell'indice UNIQUE su {@code app_user.email}
     * risaliva come {@code DataIntegrityViolationException} che il {@code DataIntegrityExceptionHandler}
     * <b>rilancia</b> per le violazioni non-FK &rarr; <b>500</b>, mentre il formulaire admin aveva gia' un
     * ramo {@code 409} rimasto codice morto.
     */
    @Test
    void creating_a_coach_with_an_existing_email_is_conflict_not_server_error() throws Exception {
        mockMvc.perform(post("/coach")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Paul","lastName":"Doublon","email":"admin@club.fr",
                                 "password":"password123"}
                                """))
                .andExpect(status().isConflict())
                // Ticket 50: il 409 non e' nudo. La collisione qui viene da un ADMIN, il che rende evidente
                // perche' il testo non puo' nominare un tipo di account.
                .andExpect(jsonPath("$.message").value(
                        "Cette adresse email est déjà utilisée par un autre compte."));
    }

    // ---- creazione: lo stato nel body e' ignorato, forzato ACTIVE ----

    @Test
    void post_coach_forces_active_ignoring_the_body_status() throws Exception {
        MvcResult result = mockMvc.perform(post("/coach")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Paul","lastName":"Durand","email":"paul@club.fr",
                                 "password":"password123","registrationDate":"%s","status":"INACTIVE"}
                                """.formatted(LocalDate.now())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        int id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
        assertThat(coachDao.findById(id).orElseThrow().getStatus()).isEqualTo(CoachStatus.ACTIVE);
    }

    // ---- helper ----

    private ResultActions setStatus(int coachId, String status) throws Exception {
        return mockMvc.perform(put("/coach/" + coachId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"firstName":"Sophie","lastName":"Martin","status":"%s"}
                        """.formatted(status)));
    }

    private ResultActions createCourseRequest(int coachId, LocalDate date) throws Exception {
        return mockMvc.perform(post("/course")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"date":"%s","courseStatus":"OPEN","minParticipants":1,"maxParticipants":8,
                         "startTime":"09:00:00","endTime":"10:00:00",
                         "coach":{"id":%d},"courseType":{"id":%d}}
                        """.formatted(date, coachId, courseType.getId())));
    }

    private ResultActions updateCourseCoach(int courseId, int coachId, LocalDate date) throws Exception {
        return mockMvc.perform(put("/course/" + courseId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"date":"%s","courseStatus":"OPEN","minParticipants":1,"maxParticipants":8,
                         "startTime":"09:00:00","endTime":"10:00:00","coach":{"id":%d}}
                        """.formatted(date, coachId)));
    }

    private Coach persistCoach(CoachStatus status) {
        Coach coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach" + (++coachCounter) + "@club.fr");
        coach.setPassword(passwordEncoder.encode(PASSWORD));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coach.setStatus(status);
        return coachDao.save(coach);
    }

    private Course persistCourse(Coach coach, LocalDate date) {
        Course course = new Course();
        course.setDate(date);
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(1);
        course.setMaxParticipants(8);
        course.setCoach(coach);
        course.setCourseType(courseType);
        return courseDao.save(course);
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
