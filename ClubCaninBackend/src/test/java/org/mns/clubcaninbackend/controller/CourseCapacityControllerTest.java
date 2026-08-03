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
 * Test d'integrazione della <b>regola di capienza</b> su {@code PUT /course/{id}}:
 * {@code maxParticipants} non puo' scendere sotto il numero di prenotazioni gia' {@code CONFIRMED}.
 *
 * <p><b>Il difetto.</b> Ne' il formulaire (che validava solo {@code min(1)}) ne' il controller
 * guardavano l'occupazione. Portare una séance piena da 8 a 3 posti produceva un'occupazione
 * impossibile — «6/3» nella lista admin — e, cosa peggiore, {@code freePlaces} <b>negativo</b> nel
 * <b>catalogo pubblico</b>: {@link org.mns.clubcaninbackend.dto.CatalogueItem} calcola
 * {@code maxParticipants - confirmed} senza clamp. La corruzione usciva dall'area admin e si vedeva
 * sul percorso visiteur.
 *
 * <p>Il clamp lato catalogo non sarebbe stata la correzione giusta: avrebbe <i>nascosto</i> il dato
 * incoerente invece di impedirne la creazione. Qui si verifica l'invariante dove viene violata — in
 * scrittura — e si controlla anche l'effetto a valle sul catalogo pubblico.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CourseCapacityControllerTest {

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
    private Course course;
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

        // Séance à venir, 8 places, 3 inscriptions CONFIRMED (+ 1 CANCELLED, qui ne compte pas).
        course = createCourse(8);
        reserve(course, createDog(), ReservationStatus.CONFIRMED);
        reserve(course, createDog(), ReservationStatus.CONFIRMED);
        reserve(course, createDog(), ReservationStatus.CONFIRMED);
        reserve(course, createDog(), ReservationStatus.CANCELLED);
    }

    @Test
    void reducing_capacity_below_confirmed_is_unprocessable() throws Exception {
        mockMvc.perform(put("/course/" + course.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(2)))
                .andExpect(status().isUnprocessableEntity())
                // Il messaggio dice QUANTE sono le confermate: senza il numero l'admin non sa a cosa scendere.
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("3")));

        assertThat(courseDao.findById(course.getId()).orElseThrow().getMaxParticipants())
                .as("la capacité persistée n'a pas bougé")
                .isEqualTo(8);
    }

    /** La borne est inclusive : descendre EXACTEMENT au nombre de confirmées est légitime (séance pleine). */
    @Test
    void reducing_capacity_exactly_to_confirmed_is_allowed() throws Exception {
        mockMvc.perform(put("/course/" + course.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(3)))
                .andExpect(status().isOk());

        assertThat(courseDao.findById(course.getId()).orElseThrow().getMaxParticipants()).isEqualTo(3);
    }

    /** Les CANCELLED ne comptent pas : elles ont libéré leur place, elles ne bloquent pas la réduction. */
    @Test
    void cancelled_reservations_do_not_block_the_reduction() throws Exception {
        // 3 CONFIRMED + 1 CANCELLED : si les CANCELLED comptaient, 4 places seraient le plancher.
        mockMvc.perform(put("/course/" + course.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(3)))
                .andExpect(status().isOk());
    }

    @Test
    void increasing_capacity_is_always_allowed() throws Exception {
        mockMvc.perform(put("/course/" + course.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(12)))
                .andExpect(status().isOk());

        assertThat(courseDao.findById(course.getId()).orElseThrow().getMaxParticipants()).isEqualTo(12);
    }

    /**
     * L'effet à distance, celui qui sortait de l'espace admin : le catalogue PUBLIC exposait des places
     * libres négatives. Avec la garde en écriture, il ne peut plus y arriver.
     */
    @Test
    void public_catalogue_never_exposes_negative_free_places() throws Exception {
        mockMvc.perform(put("/course/" + course.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody(1)))
                .andExpect(status().isUnprocessableEntity());

        // Le catalogue est public : pas de token.
        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].freePlaces").value(org.hamcrest.Matchers.greaterThanOrEqualTo(0)));
    }

    // ---- helpers ----

    /** Corps d'un PUT /course complet (le formulaire admin renvoie tous les champs de OnUpdate). */
    private String updateBody(int maxParticipants) {
        return """
                {"date":"%s","courseStatus":"OPEN","maxParticipants":%d,
                 "startTime":"09:00:00","endTime":"10:00:00","coach":{"id":%d}}
                """.formatted(LocalDate.now().plusDays(10), maxParticipants, coach.getId());
    }

    private Course createCourse(int maxParticipants) {
        Course c = new Course();
        c.setDate(LocalDate.now().plusDays(10));
        c.setCourseStatus(CourseStatus.OPEN);
        c.setMinParticipants(1);
        c.setMaxParticipants(maxParticipants);
        c.setStartTime(LocalTime.of(9, 0));
        c.setEndTime(LocalTime.of(10, 0));
        c.setCoach(coach);
        c.setCourseType(courseType);
        return courseDao.save(c);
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
