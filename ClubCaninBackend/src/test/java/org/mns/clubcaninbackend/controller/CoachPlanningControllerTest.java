package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.BreedDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.dao.DogDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Breed;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.model.ReservationStatus;
import org.mns.clubcaninbackend.model.Sex;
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
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'integrazione sul planning del coach (GET /course/mine, caso d'uso C2): scoping dal
 * token (un coach vede solo le proprie seance, anti-IDOR), occupazione confirmedCount (solo
 * CONFIRMED), projection dedicata senza partecipanti/proprietari (RGPD) e gating (403 per
 * membre/admin, 401 per anonimo). Account creati via DAO + login sul profilo test (H2), come
 * in {@code RbacControllerTest}/{@code CatalogueControllerTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CoachPlanningControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired MemberDao memberDao;
    @Autowired CoachDao coachDao;
    @Autowired BreedDao breedDao;
    @Autowired DogDao dogDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired CourseDao courseDao;
    @Autowired ReservationDao reservationDao;

    private static final String PASSWORD = "password123";

    private String coachAToken;
    private String coachBToken;
    private String memberToken;
    private String adminToken;
    private Coach coachA;
    private Coach coachB;
    private CourseType courseType;
    private Member owner;
    private Breed breed;
    private int dogCounter = 0;

    @BeforeEach
    void setUp() throws Exception {
        coachA = createCoach("coach-a@club.fr");
        coachAToken = login("coach-a@club.fr");
        coachB = createCoach("coach-b@club.fr");
        coachBToken = login("coach-b@club.fr");

        memberToken = registerAndLogin("member@club.fr");
        owner = (Member) appUserDao.findByEmail("member@club.fr").orElseThrow();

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
        courseType.setName("Ecole du chiot");
        courseType.setDescription("Socialisation des chiots");
        courseType.setAgeMin(0);
        courseType.setAgeMax(5);
        courseTypeDao.save(courseType);

        breed = new Breed();
        breed.setName("Labrador");
        breedDao.save(breed);
    }

    // ---- successo: scoping, ordinamento, forma ----

    @Test
    void planning_returns_only_own_courses_ordered_by_date_time() throws Exception {
        // Create fuori ordine: la seance piu lontana prima, la piu vicina dopo.
        Course later = createCourse(coachA, LocalDate.of(2026, 9, 20), LocalTime.of(11, 0), 8);
        Course sooner = createCourse(coachA, LocalDate.of(2026, 9, 15), LocalTime.of(9, 0), 8);
        // Seance di un altro coach: non deve comparire nel planning di A (anti-IDOR).
        createCourse(coachB, LocalDate.of(2026, 9, 10), LocalTime.of(8, 0), 8);

        getMine(coachAToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                // ordinate per data/ora crescente: prima la seance piu vicina.
                .andExpect(jsonPath("$[0].id").value(sooner.getId()))
                .andExpect(jsonPath("$[1].id").value(later.getId()));
    }

    @Test
    void planning_exposes_occupancy_and_course_fields() throws Exception {
        Course course = createCourse(coachA, LocalDate.of(2026, 9, 15), LocalTime.of(9, 0), 8);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CONFIRMED);

        getMine(coachAToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(course.getId()))
                .andExpect(jsonPath("$[0].date").value("2026-09-15"))
                .andExpect(jsonPath("$[0].startTime").value("09:00:00"))
                .andExpect(jsonPath("$[0].endTime").value("10:00:00"))
                .andExpect(jsonPath("$[0].courseStatus").value("OPEN"))
                .andExpect(jsonPath("$[0].courseType.id").value(courseType.getId()))
                .andExpect(jsonPath("$[0].courseType.name").value("Ecole du chiot"))
                .andExpect(jsonPath("$[0].confirmedCount").value(2))
                .andExpect(jsonPath("$[0].maxParticipants").value(8));
    }

    @Test
    void planning_confirmed_count_ignores_cancelled() throws Exception {
        Course course = createCourse(coachA, LocalDate.of(2026, 9, 15), LocalTime.of(9, 0), 8);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CANCELLED);
        reserve(course, ReservationStatus.CANCELLED);

        // 3 CONFIRMED ; le CANCELLED non occupano (coerente col catalogo).
        getMine(coachAToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].confirmedCount").value(3));
    }

    @Test
    void planning_never_leaks_participants_or_owners() throws Exception {
        Course course = createCourse(coachA, LocalDate.of(2026, 9, 15), LocalTime.of(9, 0), 8);
        reserve(course, ReservationStatus.CONFIRMED);

        getMine(coachAToken)
                .andExpect(status().isOk())
                // Canary anti-leak (stile 09): nessuna chiave partecipanti/proprietario/cane.
                .andExpect(jsonPath("$[0].reservations").doesNotExist())
                .andExpect(jsonPath("$..owner").doesNotExist())
                .andExpect(jsonPath("$..dog").doesNotExist())
                .andExpect(jsonPath("$[0].minParticipants").doesNotExist())
                // Nessuna email di nessuno trapela nel payload grezzo.
                .andExpect(content().string(not(containsString("member@club.fr"))))
                .andExpect(content().string(not(containsString("coach-a@club.fr"))));
    }

    @Test
    void coach_without_courses_returns_empty_list() throws Exception {
        getMine(coachBToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ---- gating: solo il coach ha un planning ----

    @Test
    void member_on_planning_is_forbidden() throws Exception {
        getMine(memberToken).andExpect(status().isForbidden());
    }

    @Test
    void admin_on_planning_is_forbidden() throws Exception {
        getMine(adminToken).andExpect(status().isForbidden());
    }

    @Test
    void planning_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/course/mine")).andExpect(status().isUnauthorized());
    }

    // ---- helper ----

    private Coach createCoach(String email) {
        Coach coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail(email);
        coach.setPassword(passwordEncoder.encode(PASSWORD));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        return coachDao.save(coach);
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

    private ResultActions getMine(String token) throws Exception {
        return mockMvc.perform(get("/course/mine").header("Authorization", "Bearer " + token));
    }

    private Course createCourse(Coach coach, LocalDate date, LocalTime startTime, int maxParticipants) {
        Course course = new Course();
        course.setDate(date);
        course.setStartTime(startTime);
        course.setEndTime(startTime.plusHours(1));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(1);
        course.setMaxParticipants(maxParticipants);
        course.setCoach(coach);
        course.setCourseType(courseType);
        return courseDao.save(course);
    }

    private Dog createDog() {
        Dog dog = new Dog();
        dog.setName("Rex" + (++dogCounter));
        dog.setSex(Sex.MALE);
        dog.setDateOfBirth(LocalDate.of(2025, 1, 1));
        dog.setOwner(owner);
        dog.setBreed(breed);
        return dogDao.save(dog);
    }

    private void reserve(Course course, ReservationStatus status) {
        Dog dog = createDog();
        Reservation reservation = new Reservation();
        reservation.setId(new Reservation.Key(course.getId(), dog.getId()));
        reservation.setCourse(course);
        reservation.setDog(dog);
        reservation.setReservationStatus(status);
        reservation.setMadeAt(LocalDateTime.now());
        reservationDao.save(reservation);
    }
}
