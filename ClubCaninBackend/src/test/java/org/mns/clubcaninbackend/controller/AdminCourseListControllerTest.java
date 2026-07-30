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
 * Test d'integrazione sulla vista di gestione dell'admin (GET /course/list, ticket 34): storico +
 * future in un colpo (a differenza del catalogo pubblico, solo-futuro), occupazione confirmedCount
 * (solo CONFIRMED), filtri status/coachId, ordinamento decrescente, projection dedicata senza
 * partecipanti/proprietari (RGPD) e gating (403 membre, 401 anonimo). Include un canary: il catalogo
 * pubblico resta invariato (solo future). Account creati via DAO + login (H2), come in
 * {@code CoachPlanningControllerTest}/{@code CatalogueControllerTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminCourseListControllerTest {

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
    // Date ancorate a today per distinguere passate/future in modo deterministico (no dipendenza dal
    // vero "oggi"): il catalogo pubblico filtra su date >= today.
    private static final LocalDate TODAY = LocalDate.now();
    private static final LocalDate PAST = TODAY.minusDays(30);
    private static final LocalDate FUTURE = TODAY.plusDays(30);

    private String adminToken;
    private String memberToken;
    private Coach coachA;
    private Coach coachB;
    private CourseType courseType;
    private Member owner;
    private Breed breed;
    private int dogCounter = 0;

    @BeforeEach
    void setUp() throws Exception {
        coachA = createCoach("coach-a@club.fr");
        coachB = createCoach("coach-b@club.fr");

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

    // ---- successo: storico + future, forma, ordinamento ----

    @Test
    void list_returns_past_and_future_seances_in_all_states() throws Exception {
        createCourse(coachA, PAST, LocalTime.of(9, 0), 8, CourseStatus.COMPLETED);
        createCourse(coachA, FUTURE, LocalTime.of(10, 0), 8, CourseStatus.OPEN);
        createCourse(coachA, FUTURE, LocalTime.of(11, 0), 8, CourseStatus.CANCELLED);

        getList(adminToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void list_is_ordered_by_date_time_descending() throws Exception {
        // Create fuori ordine.
        Course past = createCourse(coachA, PAST, LocalTime.of(9, 0), 8, CourseStatus.COMPLETED);
        Course futureLate = createCourse(coachA, FUTURE, LocalTime.of(15, 0), 8, CourseStatus.OPEN);
        Course futureEarly = createCourse(coachA, FUTURE, LocalTime.of(9, 0), 8, CourseStatus.OPEN);

        // Decrescente per data poi ora: future prima (ora piu tarda in cima), passata in fondo.
        getList(adminToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(futureLate.getId()))
                .andExpect(jsonPath("$[1].id").value(futureEarly.getId()))
                .andExpect(jsonPath("$[2].id").value(past.getId()));
    }

    @Test
    void list_exposes_occupancy_and_all_fields() throws Exception {
        Course course = createCourse(coachA, FUTURE, LocalTime.of(9, 0), 8, CourseStatus.OPEN);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CONFIRMED);

        getList(adminToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(course.getId()))
                .andExpect(jsonPath("$[0].date").value(FUTURE.toString()))
                .andExpect(jsonPath("$[0].startTime").value("09:00:00"))
                .andExpect(jsonPath("$[0].endTime").value("10:00:00"))
                .andExpect(jsonPath("$[0].courseStatus").value("OPEN"))
                .andExpect(jsonPath("$[0].courseType.id").value(courseType.getId()))
                .andExpect(jsonPath("$[0].courseType.name").value("Ecole du chiot"))
                .andExpect(jsonPath("$[0].coach.id").value(coachA.getId()))
                .andExpect(jsonPath("$[0].coach.firstName").value("Sophie"))
                .andExpect(jsonPath("$[0].coach.lastName").value("Martin"))
                .andExpect(jsonPath("$[0].confirmedCount").value(2))
                .andExpect(jsonPath("$[0].maxParticipants").value(8));
    }

    @Test
    void confirmed_count_ignores_cancelled_reservations() throws Exception {
        Course course = createCourse(coachA, FUTURE, LocalTime.of(9, 0), 8, CourseStatus.OPEN);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CANCELLED);

        // 2 CONFIRMED ; le CANCELLED non occupano.
        getList(adminToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].confirmedCount").value(2));
    }

    // ---- filtri ----

    @Test
    void status_filter_returns_only_matching_state() throws Exception {
        createCourse(coachA, PAST, LocalTime.of(9, 0), 8, CourseStatus.COMPLETED);
        Course cancelled = createCourse(coachA, FUTURE, LocalTime.of(10, 0), 8, CourseStatus.CANCELLED);
        createCourse(coachA, FUTURE, LocalTime.of(11, 0), 8, CourseStatus.OPEN);

        getList(adminToken, "?status=CANCELLED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(cancelled.getId()))
                .andExpect(jsonPath("$[0].courseStatus").value("CANCELLED"));
    }

    @Test
    void coach_filter_returns_only_that_coach_seances() throws Exception {
        createCourse(coachA, FUTURE, LocalTime.of(9, 0), 8, CourseStatus.OPEN);
        createCourse(coachA, PAST, LocalTime.of(9, 0), 8, CourseStatus.COMPLETED);
        createCourse(coachB, FUTURE, LocalTime.of(9, 0), 8, CourseStatus.OPEN);

        getList(adminToken, "?coachId=" + coachA.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].coach.id").value(coachA.getId()))
                .andExpect(jsonPath("$[1].coach.id").value(coachA.getId()));
    }

    @Test
    void coach_filter_without_seances_returns_empty_list() throws Exception {
        createCourse(coachA, FUTURE, LocalTime.of(9, 0), 8, CourseStatus.OPEN);

        getList(adminToken, "?coachId=" + coachB.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ---- canary: il catalogo pubblico resta invariato (forma distinta), il mio endpoint non lo tocca ----

    @Test
    void public_catalogue_shape_is_unchanged_and_distinct_from_admin_list() throws Exception {
        Course future = createCourse(coachA, FUTURE, LocalTime.of(10, 0), 8, CourseStatus.OPEN);
        reserve(future, ReservationStatus.CONFIRMED);

        // Catalogo pubblico (nessun token): resta 200 con la SUA forma «posti liberi» (freePlaces),
        // non l'occupazione «occupati/max» dell'admin. Due superfici diverse sulla stessa risorsa.
        // NB: il catalogo usa findAll() (nessun filtro data), quindi non e' la data a distinguere le
        // due superfici, ma auth + forma dell'occupazione + filtri. Vedi nota di chiusura del 34.
        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].freePlaces").value(7))
                .andExpect(jsonPath("$[0].confirmedCount").doesNotExist());

        // L'admin sulla stessa séance vede confirmedCount/maxParticipants, non freePlaces.
        getList(adminToken, "?coachId=" + coachA.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].confirmedCount").value(1))
                .andExpect(jsonPath("$[0].maxParticipants").value(8))
                .andExpect(jsonPath("$[0].freePlaces").doesNotExist());
    }

    // ---- RGPD: niente partecipanti/proprietari/password ----

    @Test
    void list_never_leaks_participants_or_owners() throws Exception {
        Course course = createCourse(coachA, FUTURE, LocalTime.of(9, 0), 8, CourseStatus.OPEN);
        reserve(course, ReservationStatus.CONFIRMED);

        getList(adminToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reservations").doesNotExist())
                .andExpect(jsonPath("$..owner").doesNotExist())
                .andExpect(jsonPath("$..dog").doesNotExist())
                .andExpect(jsonPath("$[0].minParticipants").doesNotExist())
                .andExpect(content().string(not(containsString("password"))))
                .andExpect(content().string(not(containsString("member@club.fr"))));
    }

    // ---- gating ----

    @Test
    void member_on_list_is_forbidden() throws Exception {
        getList(memberToken, "").andExpect(status().isForbidden());
    }

    @Test
    void list_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/course/list")).andExpect(status().isUnauthorized());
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

    private ResultActions getList(String token, String query) throws Exception {
        return mockMvc.perform(get("/course/list" + query).header("Authorization", "Bearer " + token));
    }

    private Course createCourse(Coach coach, LocalDate date, LocalTime startTime,
                               int maxParticipants, CourseStatus status) {
        Course course = new Course();
        course.setDate(date);
        course.setStartTime(startTime);
        course.setEndTime(startTime.plusHours(1));
        course.setCourseStatus(status);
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
