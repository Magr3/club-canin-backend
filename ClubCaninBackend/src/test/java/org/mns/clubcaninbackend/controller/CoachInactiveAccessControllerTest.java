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
import org.mns.clubcaninbackend.model.Breed;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.CoachStatus;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Canary sulla dottrina «risorse del club» applicata al coach <b>INACTIVE</b> (ticket 16). La regola:
 * un coach ritirato non tocca più le <b>risorse del club</b> (validare una competenza → 403, coperto da
 * {@code AcquiredSkillValidationControllerTest.inactive_coach_is_forbidden}), ma <b>legge</b> le proprie
 * séance e i propri partecipanti, <b>modifica</b> il proprio profilo e <b>usa la messaggeria</b> — canale
 * e persona, non risorsa del club (analogo del membre {@code SUSPENDED}).
 *
 * <p>Oggi queste quattro superfici lasciano passare l'INACTIVE <b>per omissione</b>: nessuna di esse
 * gatea sullo stato del coach, quindi il comportamento è corretto ma non <b>sorvegliato</b>. È la stessa
 * lezione del ticket 09 (invariante {@code default-view-inclusion}): una proprietà rispettata per default
 * non è garantita finché un test non fallisce se qualcuno la ribalta. Se domani si aggiungesse per zelo un
 * gate di stato su una di queste rotte, uno di questi test diventerebbe rosso.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CoachInactiveAccessControllerTest {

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

    private String inactiveCoachToken;
    private Coach activeCoach;
    private Course ownCourse;

    @BeforeEach
    void setUp() throws Exception {
        // coachA è INACTIVE: è il soggetto del canary. coachB resta ACTIVE (destinatario messaggeria).
        Coach inactiveCoach = createCoach("coach-inactive@club.fr", CoachStatus.INACTIVE);
        inactiveCoachToken = login("coach-inactive@club.fr");
        activeCoach = createCoach("coach-active@club.fr", CoachStatus.ACTIVE);

        registerAndLogin("member@club.fr");
        Member owner = (Member) appUserDao.findByEmail("member@club.fr").orElseThrow();

        CourseType courseType = new CourseType();
        courseType.setName("Adulte");
        courseType.setDescription("Cours adulte");
        courseType.setAgeMin(0);
        courseType.setAgeMax(null);
        courseTypeDao.save(courseType);

        Breed breed = new Breed();
        breed.setName("Berger");
        breedDao.save(breed);

        // una séance animata dal coach INACTIVE, con un partecipante CONFIRMED (storico: resta sua)
        ownCourse = new Course();
        ownCourse.setDate(LocalDate.of(2026, 8, 3));
        ownCourse.setStartTime(LocalTime.of(9, 0));
        ownCourse.setEndTime(LocalTime.of(10, 0));
        ownCourse.setCourseStatus(CourseStatus.OPEN);
        ownCourse.setMinParticipants(1);
        ownCourse.setMaxParticipants(8);
        ownCourse.setCoach(inactiveCoach);
        ownCourse.setCourseType(courseType);
        courseDao.save(ownCourse);

        Dog rex = new Dog();
        rex.setName("Rex");
        rex.setSex(Sex.MALE);
        rex.setDateOfBirth(LocalDate.of(2023, 1, 1));
        rex.setOwner(owner);
        rex.setBreed(breed);
        dogDao.save(rex);

        Reservation reservation = new Reservation();
        reservation.setId(new Reservation.Key(ownCourse.getId(), rex.getId()));
        reservation.setCourse(ownCourse);
        reservation.setDog(rex);
        reservation.setReservationStatus(ReservationStatus.CONFIRMED);
        reservation.setMadeAt(LocalDateTime.now());
        reservationDao.save(reservation);
    }

    @Test
    void inactive_coach_reads_own_planning() throws Exception {
        mockMvc.perform(get("/course/mine")
                        .header("Authorization", "Bearer " + inactiveCoachToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(ownCourse.getId()));
    }

    @Test
    void inactive_coach_reads_own_participants() throws Exception {
        mockMvc.perform(get("/course/" + ownCourse.getId() + "/participants")
                        .header("Authorization", "Bearer " + inactiveCoachToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participants.length()").value(1))
                .andExpect(jsonPath("$.participants[0].name").value("Rex"));
    }

    @Test
    void inactive_coach_updates_own_profile() throws Exception {
        mockMvc.perform(put("/profile/me")
                        .header("Authorization", "Bearer " + inactiveCoachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Sophie","lastName":"Ritirata","phoneNumber":"0699887766","photo":null}
                                """))
                .andExpect(status().isNoContent());
    }

    @Test
    void inactive_coach_sends_message() throws Exception {
        // coach → altro coach: ammesso dalla matrice (MessagePolicy per ruolo, non per stato)
        mockMvc.perform(post("/messages")
                        .header("Authorization", "Bearer " + inactiveCoachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientId":%d,"content":"Bonjour, une question sur un élève."}
                                """.formatted(activeCoach.getId())))
                .andExpect(status().isCreated());
    }

    // ---- helper ----

    private Coach createCoach(String email, CoachStatus status) {
        Coach coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail(email);
        coach.setPassword(passwordEncoder.encode(PASSWORD));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coach.setStatus(status);
        return coachDao.save(coach);
    }

    private void registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","email":"%s","password":"%s","phoneNumber":"0612345678"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated());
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
