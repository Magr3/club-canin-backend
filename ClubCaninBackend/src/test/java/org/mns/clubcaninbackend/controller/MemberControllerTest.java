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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'integrazione della <b>cascata di annullamento alla sospensione/bannissement</b> (ticket 15):
 * portando un membre a SUSPENDED/BANNED via {@code PUT /member/{id}} (l'unico punto di transizione),
 * tutte le sue prenotazioni non ancora consumate ({@code course.date >= oggi}, oggi incluso) non
 * annullate passano a CANCELLED nella stessa transazione — le passate restano storia, e
 * {@code freePlaces} si aggiorna da se (conta solo le CONFIRMED). Dati creati via DAO nel profilo
 * test (H2); token admin emesso via login, come negli altri test controller.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MemberControllerTest {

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
    private Dog dog;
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

        dog = createDog();
    }

    // ---- test-firma (c): 2 future + 1 oggi + 1 passata ----

    @Test
    void suspension_cancels_all_upcoming_including_today_and_keeps_past() throws Exception {
        Course future1 = createCourse(LocalDate.now().plusDays(10));
        Course future2 = createCourse(LocalDate.now().plusDays(20));
        Course today = createCourse(LocalDate.now());
        Course past = createCourse(LocalDate.now().minusDays(10));
        reserve(future1, ReservationStatus.CONFIRMED);
        reserve(future2, ReservationStatus.CONFIRMED);
        reserve(today, ReservationStatus.CONFIRMED);
        reserve(past, ReservationStatus.CONFIRMED);

        suspend(owner.getId(), "SUSPENDED");

        // Le 3 non consumate annullate, la passata resta CONFIRMED (storia).
        assertThat(statusOf(future1)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(future2)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(today)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(past)).isEqualTo(ReservationStatus.CONFIRMED);

        // freePlaces: +1 sui 3 corsi non-passati (8 su 8), invariato sul passato (7 su 8).
        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                .andExpect(freePlaces(future1).value(8))
                .andExpect(freePlaces(future2).value(8))
                .andExpect(freePlaces(today).value(8))
                .andExpect(freePlaces(past).value(7));
    }

    // ---- BANNED: stesso effetto sulle non consumate ----

    @Test
    void ban_cancels_upcoming_like_suspension() throws Exception {
        Course future = createCourse(LocalDate.now().plusDays(10));
        Course past = createCourse(LocalDate.now().minusDays(10));
        reserve(future, ReservationStatus.CONFIRMED);
        reserve(past, ReservationStatus.CONFIRMED);

        suspend(owner.getId(), "BANNED");

        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(past)).isEqualTo(ReservationStatus.CONFIRMED);
    }

    // ---- boundary data: oggi annullata, ieri conservata ----

    @Test
    void boundary_today_is_cancelled_and_yesterday_is_kept() throws Exception {
        Course today = createCourse(LocalDate.now());
        Course yesterday = createCourse(LocalDate.now().minusDays(1));
        reserve(today, ReservationStatus.CONFIRMED);
        reserve(yesterday, ReservationStatus.CONFIRMED);

        suspend(owner.getId(), "SUSPENDED");

        assertThat(statusOf(today)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(yesterday)).isEqualTo(ReservationStatus.CONFIRMED);
    }

    // ---- riattivazione: nessun ripristino ----

    @Test
    void reactivation_does_not_restore_cancelled_reservations() throws Exception {
        Course future = createCourse(LocalDate.now().plusDays(10));
        reserve(future, ReservationStatus.CONFIRMED);
        suspend(owner.getId(), "SUSPENDED");
        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CANCELLED);

        // ACTIVE non ricrea le iscrizioni: restano CANCELLED (il membre riprenota se c'e posto).
        suspend(owner.getId(), "ACTIVE");
        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CANCELLED);
    }

    // ---- nessuna regressione ACTIVE -> ACTIVE ----

    @Test
    void active_to_active_update_does_not_touch_reservations() throws Exception {
        Course future = createCourse(LocalDate.now().plusDays(10));
        reserve(future, ReservationStatus.CONFIRMED);

        // L'admin modifica solo l'anagrafica di un membre attivo (resta ACTIVE).
        mockMvc.perform(put("/member/" + owner.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marianne","lastName":"Curie","memberStatus":"ACTIVE"}
                                """))
                .andExpect(status().isNoContent());

        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CONFIRMED);
    }

    // ---- idempotenza: ri-sospendere e un no-op ----

    @Test
    void re_suspending_is_idempotent_no_op() throws Exception {
        Course future = createCourse(LocalDate.now().plusDays(10));
        reserve(future, ReservationStatus.CONFIRMED);
        suspend(owner.getId(), "SUSPENDED");
        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CANCELLED);

        // Seconda sospensione: la query non trova prenotazioni attive -> nessuna modifica.
        suspend(owner.getId(), "SUSPENDED");
        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CANCELLED);
        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                .andExpect(freePlaces(future).value(8));
    }

    // ---- helper ----

    private void suspend(int memberId, String status) throws Exception {
        mockMvc.perform(put("/member/" + memberId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","memberStatus":"%s"}
                                """.formatted(status)))
                .andExpect(status().isNoContent());
    }

    private ReservationStatus statusOf(Course course) {
        return reservationDao.findById(new Reservation.Key(course.getId(), dog.getId()))
                .orElseThrow()
                .getReservationStatus();
    }

    private org.springframework.test.web.servlet.result.JsonPathResultMatchers freePlaces(Course course) {
        return jsonPath("$[?(@.id == %d)].freePlaces".formatted(course.getId()));
    }

    private Course createCourse(LocalDate date) {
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

    private Dog createDog() {
        Dog d = new Dog();
        d.setName("Rex" + (++dogCounter));
        d.setSex(Sex.MALE);
        d.setDateOfBirth(LocalDate.of(2022, 1, 1));
        d.setOwner(owner);
        d.setBreed(breed);
        return dogDao.save(d);
    }

    private void reserve(Course course, ReservationStatus status) {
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
