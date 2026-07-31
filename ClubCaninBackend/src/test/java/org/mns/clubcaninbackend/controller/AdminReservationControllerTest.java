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
 * Test d'integrazione sulla lista prenotazioni dell'admin (ticket 35): {@code GET /reservation/list}
 * (maquette {@code 07}). Verifica: la projection a finalità dichiarata (gestione amministrativa —
 * identità proprietario, nome/età cane, id/tipo/data séance, {@code reservationStatus} reale); i
 * filtri opzionali e combinabili {@code ?courseId}/{@code ?memberId}/{@code ?status}; il gating
 * {@code @IsAdmin} (403 membre, 401 anonimo — chiude la falla dell'hardening 02); il canary anti-leak
 * (niente {@code password}, grafo entità o {@code comment}); una CONFIRMED su séance passata presente
 * col suo stato reale (la «Terminée» è derivata dal FE, non un valore d'enum); e — canary di non
 * regressione — che gli endpoint owner-scoped restino invariati. Account creati via DAO + login (H2),
 * come in {@link AdminDogControllerTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminReservationControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired CoachDao coachDao;
    @Autowired BreedDao breedDao;
    @Autowired DogDao dogDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired CourseDao courseDao;
    @Autowired ReservationDao reservationDao;

    private static final String PASSWORD = "password123";

    private String adminToken;
    private String memberToken;
    private Coach coach;
    private CourseType courseType;
    private Member owner;
    private Breed breed;

    @BeforeEach
    void setUp() throws Exception {
        coach = createCoach("coach@club.fr");

        memberToken = registerAndLogin("Marie", "Curie", "member@club.fr");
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
        courseType.setName("Sociabilisation chiot");
        courseType.setDescription("Cours chiot");
        courseType.setAgeMin(0);
        courseType.setAgeMax(12);
        courseTypeDao.save(courseType);

        breed = new Breed();
        breed.setName("Berger");
        breedDao.save(breed);
    }

    // ---- forma della projection ----

    @Test
    void list_returns_reservations_with_item_fields() throws Exception {
        Dog nala = createDog(owner, "Nala");
        Course course = createCourse(LocalDate.of(2026, 3, 29), LocalTime.of(13, 30), CourseStatus.OPEN);
        reserve(course, nala, ReservationStatus.CONFIRMED);

        getList(adminToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].owner.id").value(owner.getId()))
                .andExpect(jsonPath("$[0].owner.firstName").value("Marie"))
                .andExpect(jsonPath("$[0].owner.lastName").value("Curie"))
                .andExpect(jsonPath("$[0].dog.id").value(nala.getId()))
                .andExpect(jsonPath("$[0].dog.name").value("Nala"))
                .andExpect(jsonPath("$[0].dog.ageInMonths").isNumber())
                .andExpect(jsonPath("$[0].course.id").value(course.getId()))
                .andExpect(jsonPath("$[0].course.courseType.name").value("Sociabilisation chiot"))
                .andExpect(jsonPath("$[0].course.date").value("2026-03-29"))
                .andExpect(jsonPath("$[0].course.startTime").value("13:30:00"))
                .andExpect(jsonPath("$[0].reservationStatus").value("CONFIRMED"));
    }

    @Test
    void list_returns_reservations_of_several_members() throws Exception {
        Member other = register("Paul", "Durand", "other@club.fr");

        Course course = createCourse(LocalDate.of(2026, 4, 5), LocalTime.of(10, 0), CourseStatus.OPEN);
        reserve(course, createDog(owner, "Nala"), ReservationStatus.CONFIRMED);
        reserve(course, createDog(other, "Rex"), ReservationStatus.CANCELLED);

        getList(adminToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    // ---- filtri opzionali e combinabili ----

    @Test
    void list_filters_by_course() throws Exception {
        Dog nala = createDog(owner, "Nala");
        Course c1 = createCourse(LocalDate.of(2026, 3, 29), LocalTime.of(13, 30), CourseStatus.OPEN);
        Course c2 = createCourse(LocalDate.of(2026, 4, 30), LocalTime.of(9, 0), CourseStatus.OPEN);
        reserve(c1, nala, ReservationStatus.CONFIRMED);
        reserve(c2, nala, ReservationStatus.CONFIRMED);

        getList(adminToken, "?courseId=" + c1.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].course.id").value(c1.getId()));
    }

    @Test
    void list_filters_by_member() throws Exception {
        Member other = register("Paul", "Durand", "other@club.fr");

        Course course = createCourse(LocalDate.of(2026, 4, 5), LocalTime.of(10, 0), CourseStatus.OPEN);
        reserve(course, createDog(owner, "Nala"), ReservationStatus.CONFIRMED);
        reserve(course, createDog(other, "Rex"), ReservationStatus.CONFIRMED);

        getList(adminToken, "?memberId=" + owner.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].owner.id").value(owner.getId()))
                .andExpect(jsonPath("$[0].dog.name").value("Nala"));
    }

    @Test
    void list_filters_by_status() throws Exception {
        Dog nala = createDog(owner, "Nala");
        Course c1 = createCourse(LocalDate.of(2026, 3, 29), LocalTime.of(13, 30), CourseStatus.OPEN);
        Course c2 = createCourse(LocalDate.of(2026, 4, 30), LocalTime.of(9, 0), CourseStatus.OPEN);
        reserve(c1, nala, ReservationStatus.CONFIRMED);
        reserve(c2, nala, ReservationStatus.CANCELLED);

        getList(adminToken, "?status=CANCELLED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reservationStatus").value("CANCELLED"))
                .andExpect(jsonPath("$[0].course.id").value(c2.getId()));
    }

    @Test
    void list_filters_are_combinable() throws Exception {
        Dog nala = createDog(owner, "Nala");
        Course course = createCourse(LocalDate.of(2026, 3, 29), LocalTime.of(13, 30), CourseStatus.OPEN);
        reserve(course, nala, ReservationStatus.CONFIRMED);
        // stessa séance, stesso socio, ma stato diverso: solo la CONFIRMED passa i tre filtri insieme
        Dog fido = createDog(owner, "Fido");
        reserve(course, fido, ReservationStatus.CANCELLED);

        getList(adminToken, "?courseId=" + course.getId() + "&memberId=" + owner.getId() + "&status=CONFIRMED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].dog.name").value("Nala"))
                .andExpect(jsonPath("$[0].reservationStatus").value("CONFIRMED"));
    }

    // ---- «Terminée» è derivata: la CONFIRMED su séance passata resta CONFIRMED ----

    @Test
    void list_keeps_confirmed_status_on_past_course() throws Exception {
        Dog nala = createDog(owner, "Nala");
        Course past = createCourse(LocalDate.of(2020, 1, 1), LocalTime.of(10, 0), CourseStatus.COMPLETED);
        reserve(past, nala, ReservationStatus.CONFIRMED);

        getList(adminToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                // nessuno stato «Terminée» d'enum: resta CONFIRMED, la label la deriva il FE dalla data
                .andExpect(jsonPath("$[0].reservationStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$[0].course.date").value("2020-01-01"));
    }

    // ---- gating @IsAdmin (chiude la falla hardening 02) ----

    @Test
    void list_for_member_is_forbidden() throws Exception {
        getList(memberToken, "").andExpect(status().isForbidden());
    }

    @Test
    void list_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/reservation/list")).andExpect(status().isUnauthorized());
    }

    // ---- canary anti-leak ----

    @Test
    void list_never_leaks_password_or_raw_graph() throws Exception {
        Dog nala = createDog(owner, "Nala");
        Course course = createCourse(LocalDate.of(2026, 3, 29), LocalTime.of(13, 30), CourseStatus.OPEN);
        reserve(course, nala, ReservationStatus.CONFIRMED);

        getList(adminToken, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..password").doesNotExist())
                .andExpect(jsonPath("$[0].owner.dogs").doesNotExist())
                .andExpect(jsonPath("$[0].owner.reservations").doesNotExist())
                .andExpect(jsonPath("$[0].dog.reservations").doesNotExist())
                .andExpect(jsonPath("$[0].owner.email").doesNotExist())
                // la nota di prenotazione non è esposta (la colonna «Commentaire coach» è omessa)
                .andExpect(jsonPath("$..comment").doesNotExist())
                .andExpect(content().string(not(containsString("member@club.fr"))));
    }

    // ---- non regressione: gli endpoint owner-scoped restano invariati ----

    @Test
    void member_reservation_endpoint_is_unaffected() throws Exception {
        Dog nala = createDog(owner, "Nala");
        Course course = createCourse(LocalDate.of(2026, 3, 29), LocalTime.of(13, 30), CourseStatus.OPEN);
        reserve(course, nala, ReservationStatus.CONFIRMED);

        // il socio continua a leggere le proprie prenotazioni su GET /reservation (nessuna regressione)
        mockMvc.perform(get("/reservation").header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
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

    private Member register(String firstName, String lastName, String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"%s","lastName":"%s","email":"%s","password":"%s","phoneNumber":"0612345678"}
                                """.formatted(firstName, lastName, email, PASSWORD)))
                .andExpect(status().isCreated());
        return (Member) appUserDao.findByEmail(email).orElseThrow();
    }

    private String registerAndLogin(String firstName, String lastName, String email) throws Exception {
        register(firstName, lastName, email);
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
        return mockMvc.perform(get("/reservation/list" + query).header("Authorization", "Bearer " + token));
    }

    private Course createCourse(LocalDate date, LocalTime startTime, CourseStatus status) {
        Course course = new Course();
        course.setDate(date);
        course.setStartTime(startTime);
        course.setEndTime(startTime.plusHours(1));
        course.setCourseStatus(status);
        course.setMinParticipants(1);
        course.setMaxParticipants(8);
        course.setCoach(coach);
        course.setCourseType(courseType);
        return courseDao.save(course);
    }

    private Dog createDog(Member owner, String name) {
        Dog dog = new Dog();
        dog.setName(name);
        dog.setSex(Sex.FEMALE);
        dog.setDateOfBirth(LocalDate.of(2025, 11, 1));
        dog.setOwner(owner);
        dog.setBreed(breed);
        return dogDao.save(dog);
    }

    private void reserve(Course course, Dog dog, ReservationStatus status) {
        Reservation reservation = new Reservation();
        reservation.setId(new Reservation.Key(course.getId(), dog.getId()));
        reservation.setCourse(course);
        reservation.setDog(dog);
        reservation.setReservationStatus(status);
        reservation.setMadeAt(LocalDateTime.now());
        reservationDao.save(reservation);
    }
}
