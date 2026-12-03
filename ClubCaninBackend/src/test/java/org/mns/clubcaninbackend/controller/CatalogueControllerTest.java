package org.mns.clubcaninbackend.controller;

import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.BreedDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.dao.DogDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'integrazione sul catalogo pubblico: conteggio posti liberi (solo CONFIRMED),
 * data minimization (nessun partecipante/proprietario/email/minParticipants) e accesso anonimo.
 * Dati creati via DAO nel profilo test (H2), non dal seed.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CatalogueControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    CoachDao coachDao;

    @Autowired
    MemberDao memberDao;

    @Autowired
    BreedDao breedDao;

    @Autowired
    DogDao dogDao;

    @Autowired
    CourseTypeDao courseTypeDao;

    @Autowired
    CourseDao courseDao;

    @Autowired
    ReservationDao reservationDao;

    private Coach coach;
    private CourseType courseType;
    private Member owner;
    private Breed breed;
    private int dogCounter = 0;

    private void baseData() {
        coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach@club.fr");
        coach.setPassword("password123");
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coachDao.save(coach);

        courseType = new CourseType();
        courseType.setName("Ecole du chiot");
        courseType.setDescription("Socialisation des chiots");
        courseType.setAgeMin(0);
        courseType.setAgeMax(5);
        courseType.setImage("dogs/chiot.webp");
        courseTypeDao.save(courseType);

        owner = new Member();
        owner.setFirstName("Marie");
        owner.setLastName("Curie");
        owner.setEmail("owner@club.fr");
        owner.setPassword("password123");
        owner.setRegistrationDate(LocalDate.now());
        owner.setIsAdmin(false);
        owner.setMemberStatus(MemberStatus.ACTIVE);
        memberDao.save(owner);

        breed = new Breed();
        breed.setName("Labrador");
        breedDao.save(breed);
    }

    private Course createCourse(int maxParticipants, CourseStatus status) {
        return createCourse(LocalDate.now().plusDays(30), maxParticipants, status);
    }

    private Course createCourse(LocalDate date, int maxParticipants, CourseStatus status) {
        Course course = new Course();
        course.setDate(date);
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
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

    @Test
    void catalogue_free_places_equals_max_when_no_reservations() throws Exception {
        baseData();
        Course course = createCourse(8, CourseStatus.OPEN);

        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)].freePlaces".formatted(course.getId())).value(8))
                .andExpect(jsonPath("$[?(@.id == %d)].maxParticipants".formatted(course.getId())).value(8));
    }

    @Test
    void catalogue_free_places_subtracts_only_confirmed_reservations() throws Exception {
        baseData();
        Course course = createCourse(8, CourseStatus.OPEN);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CANCELLED);
        reserve(course, ReservationStatus.CANCELLED);

        // 8 - 3 CONFIRMED = 5 ; le CANCELLED non riducono i posti.
        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)].freePlaces".formatted(course.getId())).value(5));
    }

    @Test
    void catalogue_exposes_only_data_minimized_fields() throws Exception {
        baseData();
        Course course = createCourse(8, CourseStatus.OPEN);
        reserve(course, ReservationStatus.CONFIRMED);

        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                // Forma esposta: coach solo firstName/lastName, courseType con band d'eta.
                .andExpect(jsonPath("$[0].coach.firstName").value("Sophie"))
                .andExpect(jsonPath("$[0].coach.lastName").value("Martin"))
                .andExpect(jsonPath("$[0].courseType.name").value("Ecole du chiot"))
                // Campi garantiti assenti (data minimization / RGPD).
                .andExpect(jsonPath("$[0].reservations").doesNotExist())
                .andExpect(jsonPath("$[0].minParticipants").doesNotExist())
                .andExpect(jsonPath("$[0].coach.email").doesNotExist())
                .andExpect(jsonPath("$[0].coach.password").doesNotExist())
                .andExpect(jsonPath("$..owner").doesNotExist())
                // Nessuna email/telefono di nessuno trapela nel payload grezzo.
                .andExpect(content().string(not(containsString("coach@club.fr"))))
                .andExpect(content().string(not(containsString("owner@club.fr"))));
    }

    @Test
    void catalogue_is_public_and_returns_200_without_token() throws Exception {
        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk());
    }

    @Test
    void catalogue_excludes_past_and_includes_today_and_future() throws Exception {
        baseData();
        // Confine «oggi incluso» (stesso della cascata del 15): la passata sparisce, oggi e futuro restano.
        Course past = createCourse(LocalDate.now().minusDays(1), 8, CourseStatus.OPEN);
        Course today = createCourse(LocalDate.now(), 8, CourseStatus.OPEN);
        Course future = createCourse(LocalDate.now().plusDays(1), 8, CourseStatus.OPEN);

        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                // La séance passata NON compare nel catalogo pubblico (è storico, materia dell'admin).
                .andExpect(jsonPath("$[?(@.id == %d)]".formatted(past.getId())).doesNotExist())
                // La séance di oggi (boundary incluso) e quella futura compaiono.
                .andExpect(jsonPath("$[?(@.id == %d)].id".formatted(today.getId())).value(today.getId()))
                .andExpect(jsonPath("$[?(@.id == %d)].id".formatted(future.getId())).value(future.getId()));
    }

    @Test
    void catalogue_includes_future_cancelled_because_filter_is_by_date_not_status() throws Exception {
        baseData();
        // Il filtro del catalogo è sulla DATA, non sullo STATO (scelta contro la direzione B del 22):
        // una séance futura CANCELLED resta nel catalogo (compare), anche se BookingPolicy la rifiuta
        // in prenotazione. Questo test blinda la scelta: chi domani aggiungesse un filtro di stato lo
        // romperebbe qui.
        Course futureCancelled = createCourse(LocalDate.now().plusDays(3), 8, CourseStatus.CANCELLED);

        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)].id".formatted(futureCancelled.getId()))
                        .value(futureCancelled.getId()))
                .andExpect(jsonPath("$[?(@.id == %d)].courseStatus".formatted(futureCancelled.getId()))
                        .value("CANCELLED"));
    }
}
