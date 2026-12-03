package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AcquiredSkillDao;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.BreedDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.dao.SkillDao;
import org.mns.clubcaninbackend.model.AcquiredSkill;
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
import org.mns.clubcaninbackend.model.Skill;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test di POST /reservation: gli 8 casi di rifiuto (messaggio e status), il successo (201),
 * la lettura e l'annullamento delle proprie prenotazioni.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReservationControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired AppUserDao appUserDao;
    @Autowired MemberDao memberDao;
    @Autowired CoachDao coachDao;
    @Autowired BreedDao breedDao;
    @Autowired org.mns.clubcaninbackend.dao.DogDao dogDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired CourseDao courseDao;
    @Autowired ReservationDao reservationDao;
    @Autowired SkillDao skillDao;
    @Autowired AcquiredSkillDao acquiredSkillDao;

    private String tokenA;
    private String tokenB;
    private int breedId;
    private Coach coach;

    @BeforeEach
    void setUp() throws Exception {
        tokenA = registerAndLogin("owner-a@test.fr");
        tokenB = registerAndLogin("owner-b@test.fr");

        Breed breed = new Breed();
        breed.setName("Labrador");
        breedDao.save(breed);
        breedId = breed.getId();

        coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach@club.fr");
        coach.setPassword("x");
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coachDao.save(coach);
    }

    // ---- helper ----

    private String registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","email":"%s","password":"password123","phoneNumber":"0612345678"}
                                """.formatted(email)))
                .andExpect(status().isCreated());

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"password123"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private CourseType courseType(int ageMin, Integer ageMax, Skill... required) {
        CourseType type = new CourseType();
        type.setName("Type");
        type.setDescription("Description du type de cours");
        type.setAgeMin(ageMin);
        type.setAgeMax(ageMax);
        for (Skill s : required) {
            type.getRequiredSkills().add(s);
        }
        return courseTypeDao.save(type);
    }

    /** Tipo di corso senza limite di età, per i test che non riguardano l'età. */
    private CourseType adultType() {
        return courseType(0, null);
    }

    private Course course(CourseType type, CourseStatus status, LocalDate date, int maxParticipants) {
        Course course = new Course();
        course.setDate(date);
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
        course.setCourseStatus(status);
        course.setMinParticipants(1);
        course.setMaxParticipants(maxParticipants);
        course.setCoach(coach);
        course.setCourseType(type);
        return courseDao.save(course);
    }

    private int createDog(String token, String name, String dateOfBirth) throws Exception {
        MvcResult result = mockMvc.perform(post("/dog")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","sex":"MALE","dateOfBirth":"%s","breed":{"id":%d}}
                                """.formatted(name, dateOfBirth, breedId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }

    private ResultActions book(String token, int courseId, int dogId) throws Exception {
        return mockMvc.perform(post("/reservation")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"course":{"id":%d},"dog":{"id":%d}}
                        """.formatted(courseId, dogId)));
    }

    private ResultActions cancel(String token, int courseId, int dogId) throws Exception {
        return mockMvc.perform(post("/reservation/%d/%d/cancel".formatted(courseId, dogId))
                .header("Authorization", "Bearer " + token));
    }

    private ResultActions getSingle(String token, int courseId, int dogId) throws Exception {
        return mockMvc.perform(get("/reservation/%d/%d".formatted(courseId, dogId))
                .header("Authorization", "Bearer " + token));
    }

    private LocalDate futureDate() {
        return LocalDate.now().plusMonths(2);
    }

    // ---- successo ----

    @Test
    void valid_booking_returns_201_confirmed() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");

        book(tokenA, course.getId(), dog)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reservationStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.id.courseId").value(course.getId()))
                .andExpect(jsonPath("$.id.dogId").value(dog));
    }

    // ---- gli 8 rifiuti ----

    @Test
    void age_not_eligible_returns_422() throws Exception {
        // Corso per cuccioli (0-5 mesi), cane adulto.
        Course course = course(courseType(0, 5), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2020-01-01");

        book(tokenA, course.getId(), dog)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        "Le chien n'est pas dans la tranche d'âge requise pour ce type de cours."));
    }

    @Test
    void full_course_returns_422() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 1);
        int dog1 = createDog(tokenA, "Rex", "2022-01-01");
        int dog2 = createDog(tokenA, "Luna", "2022-01-01");

        book(tokenA, course.getId(), dog1).andExpect(status().isCreated());

        book(tokenA, course.getId(), dog2)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        "Cette séance est complète : plus aucune place disponible."));
    }

    @Test
    void dog_of_another_owner_returns_403() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dogOfB = createDog(tokenB, "Max", "2022-01-01");

        book(tokenA, course.getId(), dogOfB)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Ce chien ne vous appartient pas."));
    }

    @Test
    void duplicate_booking_returns_409() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");

        book(tokenA, course.getId(), dog).andExpect(status().isCreated());

        book(tokenA, course.getId(), dog)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Ce chien est déjà inscrit à cette séance."));
    }

    @Test
    void past_course_returns_422() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, LocalDate.now().minusDays(1), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");

        book(tokenA, course.getId(), dog)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Cette séance est déjà passée."));
    }

    @Test
    void non_open_course_returns_422() throws Exception {
        Course course = course(adultType(), CourseStatus.COMPLETED, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");

        book(tokenA, course.getId(), dog)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Cette séance n'est pas ouverte aux réservations."));
    }

    @Test
    void suspended_member_returns_422() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");

        Member ownerA = (Member) appUserDao.findByEmail("owner-a@test.fr").orElseThrow();
        ownerA.setMemberStatus(MemberStatus.SUSPENDED);
        memberDao.save(ownerA);

        book(tokenA, course.getId(), dog)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        "Votre compte n'est pas actif : réservation impossible."));
    }

    @Test
    void missing_required_skills_returns_422() throws Exception {
        Skill obedience = new Skill();
        obedience.setName("Obéissance");
        skillDao.save(obedience);

        Course course = course(courseType(0, null, obedience), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01"); // nessuna competenza

        book(tokenA, course.getId(), dog)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        "Ce chien ne possède pas toutes les compétences requises pour ce cours."));
    }

    @Test
    void booking_succeeds_when_required_skill_is_acquired() throws Exception {
        Skill obedience = new Skill();
        obedience.setName("Obéissance");
        skillDao.save(obedience);

        Course course = course(courseType(0, null, obedience), CourseStatus.OPEN, futureDate(), 5);
        int dogId = createDog(tokenA, "Rex", "2022-01-01");

        Dog dog = dogDaoFind(dogId);
        AcquiredSkill acquired = new AcquiredSkill();
        acquired.setId(new AcquiredSkill.Key(dogId, obedience.getId()));
        acquired.setDog(dog);
        acquired.setSkill(obedience);
        acquired.setCoach(coach);
        acquired.setAcquisitionDate(LocalDate.now());
        acquiredSkillDao.save(acquired);

        book(tokenA, course.getId(), dogId).andExpect(status().isCreated());
    }

    // ---- GET /reservation ----

    @Test
    void get_reservations_returns_only_own_all_statuses() throws Exception {
        Course courseConfirmed = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        Course courseCancelled = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");

        // Una CONFIRMED tramite API...
        book(tokenA, courseConfirmed.getId(), dog).andExpect(status().isCreated());
        // ...e una CANCELLED inserita direttamente.
        insertReservation(courseCancelled.getId(), dog, ReservationStatus.CANCELLED);

        // Prenotazione di B: non deve comparire per A.
        Course courseOfB = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dogOfB = createDog(tokenB, "Max", "2022-01-01");
        book(tokenB, courseOfB.getId(), dogOfB).andExpect(status().isCreated());

        mockMvc.perform(get("/reservation").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.reservationStatus == 'CONFIRMED')]").exists())
                .andExpect(jsonPath("$[?(@.reservationStatus == 'CANCELLED')]").exists())
                .andExpect(jsonPath("$[0].course.id").exists())
                .andExpect(jsonPath("$[0].dog.name").exists());
    }

    // ---- GET /reservation/upcoming ----

    @Test
    void get_upcoming_returns_only_future_confirmed_ordered() throws Exception {
        int dog = createDog(tokenA, "Nala", "2022-01-01");

        // Due future CONFIRMED create in disordine; la più vicina è oggi (deve essere inclusa).
        Course later = course(adultType(), CourseStatus.OPEN, LocalDate.now().plusMonths(2), 5);
        Course sooner = course(adultType(), CourseStatus.OPEN, LocalDate.now(), 5);
        book(tokenA, later.getId(), dog).andExpect(status().isCreated());
        book(tokenA, sooner.getId(), dog).andExpect(status().isCreated());

        // Una passata e una annullata: non devono comparire.
        Course pastCourse = course(adultType(), CourseStatus.OPEN, LocalDate.now().minusDays(1), 5);
        insertReservation(pastCourse.getId(), dog, ReservationStatus.CONFIRMED);
        Course cancelledCourse = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        insertReservation(cancelledCourse.getId(), dog, ReservationStatus.CANCELLED);

        mockMvc.perform(get("/reservation/upcoming").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id.courseId").value(sooner.getId()))
                .andExpect(jsonPath("$[1].id.courseId").value(later.getId()))
                .andExpect(jsonPath("$[?(@.reservationStatus != 'CONFIRMED')]").doesNotExist())
                .andExpect(jsonPath("$[0].course.id").value(sooner.getId()))
                .andExpect(jsonPath("$[0].course.date").exists())
                .andExpect(jsonPath("$[0].course.startTime").exists())
                .andExpect(jsonPath("$[0].course.endTime").exists())
                .andExpect(jsonPath("$[0].course.courseType.name").value("Type"))
                .andExpect(jsonPath("$[0].course.coach.firstName").value("Sophie"))
                .andExpect(jsonPath("$[0].course.coach.lastName").value("Martin"))
                .andExpect(jsonPath("$[0].dog.id").value(dog))
                .andExpect(jsonPath("$[0].dog.name").value("Nala"));
    }

    @Test
    void get_upcoming_excludes_other_owners() throws Exception {
        Course courseOfB = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dogOfB = createDog(tokenB, "Max", "2022-01-01");
        book(tokenB, courseOfB.getId(), dogOfB).andExpect(status().isCreated());

        mockMvc.perform(get("/reservation/upcoming").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ---- GET di una prenotazione (anti-IDOR) ----

    @Test
    void get_single_own_reservation_returns_200() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");
        book(tokenA, course.getId(), dog).andExpect(status().isCreated());

        getSingle(tokenA, course.getId(), dog)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id.courseId").value(course.getId()))
                .andExpect(jsonPath("$.id.dogId").value(dog))
                .andExpect(jsonPath("$.reservationStatus").value("CONFIRMED"));
    }

    @Test
    void get_single_reservation_of_another_owner_returns_403() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dogOfB = createDog(tokenB, "Max", "2022-01-01");
        book(tokenB, course.getId(), dogOfB).andExpect(status().isCreated());

        // A prova a leggere la prenotazione di B: 403.
        getSingle(tokenA, course.getId(), dogOfB).andExpect(status().isForbidden());
    }

    @Test
    void get_single_nonexistent_reservation_returns_404() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");

        getSingle(tokenA, course.getId(), dog).andExpect(status().isNotFound());
    }

    @Test
    void get_single_reservation_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/reservation/1/1"))
                .andExpect(status().isUnauthorized());
    }

    // ---- senza login ----

    @Test
    void booking_without_token_is_unauthorized() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        mockMvc.perform(post("/reservation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"course":{"id":%d},"dog":{"id":1}}
                                """.formatted(course.getId())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void get_reservations_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/reservation"))
                .andExpect(status().isUnauthorized());
    }

    // ---- annullamento ----

    @Test
    void cancel_own_reservation_transitions_to_cancelled_keeping_row() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");
        book(tokenA, course.getId(), dog).andExpect(status().isCreated());

        cancel(tokenA, course.getId(), dog).andExpect(status().isNoContent());

        // La riga esiste ancora (nessuna DELETE).
        Reservation reservation = reservationDao
                .findById(new Reservation.Key(course.getId(), dog)).orElseThrow();
        assertEquals(
                ReservationStatus.CANCELLED, reservation.getReservationStatus());
    }

    @Test
    void cancel_reservation_of_another_owner_returns_403_and_keeps_confirmed() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dogOfB = createDog(tokenB, "Max", "2022-01-01");
        book(tokenB, course.getId(), dogOfB).andExpect(status().isCreated());

        // A prova ad annullare la prenotazione di B: 403.
        cancel(tokenA, course.getId(), dogOfB).andExpect(status().isForbidden());

        Reservation reservation = reservationDao
                .findById(new Reservation.Key(course.getId(), dogOfB)).orElseThrow();
        assertEquals(
                ReservationStatus.CONFIRMED, reservation.getReservationStatus());
    }

    @Test
    void cancel_frees_a_spot() throws Exception {
        // Séance con un solo posto: dog1 la riempie, dog2 viene rifiutato.
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 1);
        int dog1 = createDog(tokenA, "Rex", "2022-01-01");
        int dog2 = createDog(tokenA, "Luna", "2022-01-01");
        book(tokenA, course.getId(), dog1).andExpect(status().isCreated());
        book(tokenA, course.getId(), dog2).andExpect(status().isUnprocessableEntity());

        // Annullando dog1 il posto si libera e dog2 può prenotare.
        cancel(tokenA, course.getId(), dog1).andExpect(status().isNoContent());
        book(tokenA, course.getId(), dog2).andExpect(status().isCreated());
    }

    /**
     * Non si può annullare una prenotazione su una séance passata (409).
     * La inserisco direttamente nel DB perché POST /reservation rifiuta già le séance passate.
     */
    @Test
    void cancel_reservation_on_past_course_returns_409_and_keeps_confirmed() throws Exception {
        Course course = course(adultType(), CourseStatus.COMPLETED, LocalDate.now().minusDays(30), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");
        insertReservation(course.getId(), dog, ReservationStatus.CONFIRMED);

        cancel(tokenA, course.getId(), dog)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Annulation impossible : la séance du "
                                + LocalDate.now().minusDays(30) + " est déjà passée."));

        Reservation reservation = reservationDao
                .findById(new Reservation.Key(course.getId(), dog)).orElseThrow();
        assertEquals(ReservationStatus.CONFIRMED, reservation.getReservationStatus());
    }

    /** La séance di oggi non è passata: si può ancora annullare. */
    @Test
    void cancel_reservation_on_today_course_is_still_allowed() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, LocalDate.now(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");
        insertReservation(course.getId(), dog, ReservationStatus.CONFIRMED);

        cancel(tokenA, course.getId(), dog).andExpect(status().isNoContent());

        Reservation reservation = reservationDao
                .findById(new Reservation.Key(course.getId(), dog)).orElseThrow();
        assertEquals(ReservationStatus.CANCELLED, reservation.getReservationStatus());
    }

    /**
     * Per una prenotazione di un altro deve uscire 403 e non 409
     * (il 409 rivelerebbe che la prenotazione esiste e che la séance è passata).
     */
    @Test
    void cancel_past_reservation_of_another_owner_returns_403_not_409() throws Exception {
        Course course = course(adultType(), CourseStatus.COMPLETED, LocalDate.now().minusDays(30), 5);
        int dogOfB = createDog(tokenB, "Max", "2022-01-01");
        insertReservation(course.getId(), dogOfB, ReservationStatus.CONFIRMED);

        cancel(tokenA, course.getId(), dogOfB).andExpect(status().isForbidden());
    }

    @Test
    void cancel_nonexistent_reservation_returns_404() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");

        cancel(tokenA, course.getId(), dog).andExpect(status().isNotFound());
    }

    @Test
    void cancel_already_cancelled_is_idempotent() throws Exception {
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");
        book(tokenA, course.getId(), dog).andExpect(status().isCreated());

        cancel(tokenA, course.getId(), dog).andExpect(status().isNoContent());
        cancel(tokenA, course.getId(), dog).andExpect(status().isNoContent());

        Reservation reservation = reservationDao
                .findById(new Reservation.Key(course.getId(), dog)).orElseThrow();
        assertEquals(
                ReservationStatus.CANCELLED, reservation.getReservationStatus());
    }

    @Test
    void cancel_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(post("/reservation/1/1/cancel"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void suspended_member_cannot_cancel_returns_403() throws Exception {
        // Socio sospeso (messo a SUSPENDED direttamente nel DB): non può annullare -> 403.
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");
        book(tokenA, course.getId(), dog).andExpect(status().isCreated());

        Member ownerA = (Member) appUserDao.findByEmail("owner-a@test.fr").orElseThrow();
        ownerA.setMemberStatus(MemberStatus.SUSPENDED);
        memberDao.save(ownerA);

        cancel(tokenA, course.getId(), dog).andExpect(status().isForbidden());

        // La prenotazione è ancora CONFIRMED.
        Reservation reservation = reservationDao
                .findById(new Reservation.Key(course.getId(), dog)).orElseThrow();
        assertEquals(ReservationStatus.CONFIRMED, reservation.getReservationStatus());
    }

    @Test
    void suspended_member_can_still_read_own_reservations() throws Exception {
        // Un socio sospeso può ancora leggere le sue prenotazioni.
        Course course = course(adultType(), CourseStatus.OPEN, futureDate(), 5);
        int dog = createDog(tokenA, "Rex", "2022-01-01");
        book(tokenA, course.getId(), dog).andExpect(status().isCreated());

        Member ownerA = (Member) appUserDao.findByEmail("owner-a@test.fr").orElseThrow();
        ownerA.setMemberStatus(MemberStatus.SUSPENDED);
        memberDao.save(ownerA);

        mockMvc.perform(get("/reservation").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reservationStatus").value("CONFIRMED"));
    }

    @Test
    void get_upcoming_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/reservation/upcoming"))
                .andExpect(status().isUnauthorized());
    }

    private Dog dogDaoFind(int id) {
        return dogDao.findById(id).orElseThrow();
    }

    /** Inserisce una prenotazione senza passare dalle regole (per i casi passati o annullati). */
    private void insertReservation(int courseId, int dogId, ReservationStatus status) {
        Reservation reservation = new Reservation();
        reservation.setId(new Reservation.Key(courseId, dogId));
        reservation.setCourse(courseDao.findById(courseId).orElseThrow());
        reservation.setDog(dogDaoFind(dogId));
        reservation.setReservationStatus(status);
        reservation.setMadeAt(LocalDateTime.now());
        reservationDao.save(reservation);
    }
}
