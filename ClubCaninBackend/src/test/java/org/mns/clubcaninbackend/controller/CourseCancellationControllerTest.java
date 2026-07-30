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
import org.mns.clubcaninbackend.model.MemberStatus;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'integrazione della <b>cascata di annullamento séance</b> (ticket 30), duale lato séance
 * della cascata di sospensione del 15: portando una {@code Course} a {@code CANCELLED} via
 * {@code PUT /course/{id}} (l'unico punto di transizione), tutte le sue prenotazioni {@code CONFIRMED}
 * passano a {@code CANCELLED} nella stessa transazione e il body 200 riporta quante — {@code freePlaces}
 * si aggiorna da se (conta solo le CONFIRMED). Verifica anche la guardia sulla transizione (re-PUT
 * idempotente, update non-di-stato = 0), la guardia sulla data (séance passata → 409, oggi incluso
 * ancora annullabile) e il canary sulla forma della risposta. Dati creati via DAO nel profilo test
 * (H2); token admin emesso via login, come negli altri test controller.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CourseCancellationControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired MemberDao memberDao;
    @Autowired CoachDao coachDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired CourseDao courseDao;
    @Autowired BreedDao breedDao;
    @Autowired DogDao dogDao;
    @Autowired ReservationDao reservationDao;

    private static final String PASSWORD = "password123";

    private String adminToken;
    private Coach coach;
    private CourseType courseType;
    private Breed breed;
    private Member owner;
    private int dogCounter = 0;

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

        breed = new Breed();
        breed.setName("Labrador");
        breedDao.save(breed);

        owner = new Member();
        owner.setFirstName("Marie");
        owner.setLastName("Curie");
        owner.setEmail("owner@club.fr");
        owner.setPassword(passwordEncoder.encode(PASSWORD));
        owner.setRegistrationDate(LocalDate.now());
        owner.setIsAdmin(false);
        owner.setMemberStatus(MemberStatus.ACTIVE);
        memberDao.save(owner);
    }

    // ---- test-firma: 3 CONFIRMED + 1 CANCELLED → 3 annullate, catalogo svuotato ----

    @Test
    void cancelling_a_seance_cancels_all_confirmed_and_leaves_already_cancelled_untouched() throws Exception {
        Course course = createCourse(LocalDate.now().plusDays(10), CourseStatus.OPEN);
        Dog d1 = createDog();
        Dog d2 = createDog();
        Dog d3 = createDog();
        Dog d4 = createDog();
        reserve(course, d1, ReservationStatus.CONFIRMED);
        reserve(course, d2, ReservationStatus.CONFIRMED);
        reserve(course, d3, ReservationStatus.CONFIRMED);
        reserve(course, d4, ReservationStatus.CANCELLED);

        // Body 200: le 3 CONFIRMED annullate; la gia-CANCELLED non conta.
        assertThat(cancel(course)).isEqualTo(3);

        assertThat(statusOf(course, d1)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(course, d2)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(course, d3)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(course, d4)).isEqualTo(ReservationStatus.CANCELLED);

        // freePlaces: séance senza iscritti attivi (8 su 8), conteggio corretto da se.
        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                .andExpect(freePlaces(course).value(8));
    }

    // ---- idempotenza: re-PUT su séance gia CANCELLED = 0 ----

    @Test
    void re_cancelling_an_already_cancelled_seance_is_idempotent_no_op() throws Exception {
        Course course = createCourse(LocalDate.now().plusDays(10), CourseStatus.OPEN);
        Dog dog = createDog();
        reserve(course, dog, ReservationStatus.CONFIRMED);

        assertThat(cancel(course)).isEqualTo(1);
        assertThat(statusOf(course, dog)).isEqualTo(ReservationStatus.CANCELLED);

        // Secondo PUT CANCELLED: previousStatus == CANCELLED → transizione non scatta → 0.
        assertThat(cancel(course)).isZero();
        assertThat(statusOf(course, dog)).isEqualTo(ReservationStatus.CANCELLED);
    }

    // ---- update non-di-stato: nessuna prenotazione toccata ----

    @Test
    void non_status_update_touches_no_reservation() throws Exception {
        Course course = createCourse(LocalDate.now().plusDays(10), CourseStatus.OPEN);
        Dog dog = createDog();
        reserve(course, dog, ReservationStatus.CONFIRMED);

        // Riprogrammazione (nuova data) mantenendo OPEN: 200, 0 annullate, prenotazione intatta.
        putCourse(course.getId(), "OPEN", LocalDate.now().plusDays(15))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseStatus").value("OPEN"))
                .andExpect(jsonPath("$.cancelledReservations").value(0));

        assertThat(statusOf(course, dog)).isEqualTo(ReservationStatus.CONFIRMED);
    }

    // ---- boundary data: oggi ancora annullabile ----

    @Test
    void cancelling_a_seance_of_today_is_allowed_and_cascades() throws Exception {
        Course today = createCourse(LocalDate.now(), CourseStatus.OPEN);
        Dog dog = createDog();
        reserve(today, dog, ReservationStatus.CONFIRMED);

        // Oggi incluso nel confine "non ancora consumata" (come il 15): annullamento consentito.
        assertThat(cancel(today)).isEqualTo(1);
        assertThat(statusOf(today, dog)).isEqualTo(ReservationStatus.CANCELLED);
    }

    // ---- guardia data: séance passata → 409, nulla cambiato ----

    @Test
    void cancelling_a_past_seance_is_rejected_409_and_changes_nothing() throws Exception {
        Course past = createCourse(LocalDate.now().minusDays(1), CourseStatus.OPEN);
        Dog dog = createDog();
        reserve(past, dog, ReservationStatus.CONFIRMED);

        putCourse(past.getId(), "CANCELLED", past.getDate())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("déjà passée")));

        // Rifiuto prima di persistere: lo stato resta OPEN e la prenotazione resta CONFIRMED.
        assertThat(courseDao.findById(past.getId()).orElseThrow().getCourseStatus())
                .isEqualTo(CourseStatus.OPEN);
        assertThat(statusOf(past, dog)).isEqualTo(ReservationStatus.CONFIRMED);
    }

    // ---- guardia data: la data persistita e autorevole, non quella del body ----

    @Test
    void cancelling_a_past_seance_rescheduled_forward_in_the_same_put_is_still_rejected_409() throws Exception {
        Course past = createCourse(LocalDate.now().minusDays(1), CourseStatus.OPEN);
        Dog dog = createDog();
        reserve(past, dog, ReservationStatus.CONFIRMED);

        // Il body sposta la data in avanti E annulla: il «gia passata» si valuta sulla data PERSISTITA
        // (ieri), non su quella inviata (domani) → 409. Un admin non puo lavare la storia cosi.
        putCourse(past.getId(), "CANCELLED", LocalDate.now().plusDays(1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("déjà passée")));

        assertThat(courseDao.findById(past.getId()).orElseThrow().getCourseStatus())
                .isEqualTo(CourseStatus.OPEN);
        assertThat(statusOf(past, dog)).isEqualTo(ReservationStatus.CONFIRMED);
    }

    // ---- COMPLETED → CANCELLED su séance futura: la cascata scatta (transizione, non stato) ----

    @Test
    void cancelling_a_completed_future_seance_cascades() throws Exception {
        Course course = createCourse(LocalDate.now().plusDays(3), CourseStatus.COMPLETED);
        Dog dog = createDog();
        reserve(course, dog, ReservationStatus.CONFIRMED);

        // previousStatus COMPLETED != CANCELLED e data futura: la regola d'innesco vale anche da COMPLETED.
        assertThat(cancel(course)).isEqualTo(1);
        assertThat(statusOf(course, dog)).isEqualTo(ReservationStatus.CANCELLED);
    }

    // ---- canary: il body 200 non trapela il grafo Course ----

    @Test
    void update_response_exposes_only_id_status_and_count_not_course_graph() throws Exception {
        Course course = createCourse(LocalDate.now().plusDays(10), CourseStatus.OPEN);
        reserve(course, createDog(), ReservationStatus.CONFIRMED);

        putCourse(course.getId(), "CANCELLED", course.getDate())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(course.getId()))
                .andExpect(jsonPath("$.courseStatus").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelledReservations").value(1))
                // Nessun campo del grafo Course: niente coach/prenotazioni/tipo/orari.
                .andExpect(jsonPath("$.coach").doesNotExist())
                .andExpect(jsonPath("$.reservations").doesNotExist())
                .andExpect(jsonPath("$.courseType").doesNotExist())
                .andExpect(jsonPath("$.maxParticipants").doesNotExist());
    }

    // ---- helper ----

    /**
     * Esegue il {@code PUT /course/{id}} verso {@code CANCELLED} (mantenendo la data della séance) e
     * ritorna il conteggio delle prenotazioni annullate letto dal body 200.
     */
    private int cancel(Course course) throws Exception {
        MvcResult result = putCourse(course.getId(), "CANCELLED", course.getDate())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(course.getId()))
                .andExpect(jsonPath("$.courseStatus").value("CANCELLED"))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("cancelledReservations").asInt();
    }

    private ResultActions putCourse(int courseId, String status, LocalDate date) throws Exception {
        return mockMvc.perform(put("/course/" + courseId)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"date":"%s","courseStatus":"%s","minParticipants":1,"maxParticipants":8,
                         "startTime":"09:00:00","endTime":"10:00:00","coach":{"id":%d}}
                        """.formatted(date, status, coach.getId())));
    }

    private ReservationStatus statusOf(Course course, Dog dog) {
        return reservationDao.findById(new Reservation.Key(course.getId(), dog.getId()))
                .orElseThrow()
                .getReservationStatus();
    }

    private org.springframework.test.web.servlet.result.JsonPathResultMatchers freePlaces(Course course) {
        return jsonPath("$[?(@.id == %d)].freePlaces".formatted(course.getId()));
    }

    private Course createCourse(LocalDate date, CourseStatus status) {
        Course course = new Course();
        course.setDate(date);
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
        course.setCourseStatus(status);
        course.setMinParticipants(1);
        course.setMaxParticipants(8);
        course.setCoach(coach);
        course.setCourseType(courseType);
        return courseDao.save(course);
    }

    private Dog createDog() {
        Dog d = new Dog();
        d.setName("Rex" + (++dogCounter));
        d.setSex(Sex.MALE);
        d.setDateOfBirth(LocalDate.of(2022, 1, 1));
        d.setOwner(owner);
        d.setBreed(breed);
        return dogDao.save(d);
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
