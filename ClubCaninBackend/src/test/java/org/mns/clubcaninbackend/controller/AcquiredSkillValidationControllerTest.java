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
import org.mns.clubcaninbackend.dao.DogDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.dao.SkillDao;
import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.mns.clubcaninbackend.model.AppUser;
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
import org.mns.clubcaninbackend.model.Skill;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'integrazione sull'apertura di {@code POST /acquired-skill} al coach (caso d'uso C5,
 * ADR-0005: il feedback del coach È un {@code AcquiredSkill}). Copre: coach titolare → 201 col
 * coach dal token (anti-falsificazione: il body indica un altro coach, ignorato); séance altrui,
 * prenotazione CANCELLED, coach INACTIVE, Membre → 403; anonimo → 401; doppione → 409; admin
 * invariato; e l'<b>effetto di dominio</b> — validare la competenza richiesta sblocca la prenotazione
 * altrimenti rifiutata con {@code MISSING_REQUIRED_SKILLS} (6° check di {@code BookingPolicy}).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AcquiredSkillValidationControllerTest {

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
    @Autowired SkillDao skillDao;
    @Autowired AcquiredSkillDao acquiredSkillDao;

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
    private Skill assis;

    @BeforeEach
    void setUp() throws Exception {
        coachA = createCoach("coach-a@club.fr", CoachStatus.ACTIVE);
        coachAToken = login("coach-a@club.fr");
        coachB = createCoach("coach-b@club.fr", CoachStatus.ACTIVE);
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

        courseType = createCourseType("Ecole du chiot", 0, null);
        breed = new Breed();
        breed.setName("Berger");
        breedDao.save(breed);
        assis = createSkill("Assis");
    }

    // ---- coach titolare: 201 + coach dal token (anti-falsificazione) ----

    @Test
    void coach_validates_dog_of_own_seance_with_coach_from_token() throws Exception {
        Dog rex = createDog();
        // rex ha partecipato (CONFIRMED) a una séance di A → A può validare
        reserve(createCourse(coachA, courseType), rex, ReservationStatus.CONFIRMED);

        // body indica coachB come validatore: dev'essere IGNORATO (coach dal token = A)
        postAcquiredSkill(rex.getId(), assis.getId(), coachB.getId(), coachAToken)
                .andExpect(status().isCreated());

        AcquiredSkill saved = acquiredSkillDao
                .findById(new AcquiredSkill.Key(rex.getId(), assis.getId())).orElseThrow();
        assertThat(saved.getCoach().getId()).isEqualTo(coachA.getId());
    }

    @Test
    void coach_validates_without_coach_in_body() throws Exception {
        Dog rex = createDog();
        reserve(createCourse(coachA, courseType), rex, ReservationStatus.CONFIRMED);

        // il body NON porta il coach (l'attore lo mette il server): comunque 201
        postAcquiredSkill(rex.getId(), assis.getId(), null, coachAToken)
                .andExpect(status().isCreated());

        AcquiredSkill saved = acquiredSkillDao
                .findById(new AcquiredSkill.Key(rex.getId(), assis.getId())).orElseThrow();
        assertThat(saved.getCoach().getId()).isEqualTo(coachA.getId());
    }

    // ---- acquisitionDate server-owned per il coach (il difetto: 400 sistematico su séance futura) ----

    /**
     * <b>Il difetto.</b> Il frontend inviava come {@code acquisitionDate} la data <b>della séance</b>. Su
     * una séance <b>futura</b> — cioè su tutto il planning del coach — il campo violava
     * {@code @PastOrPresent(OnCreate)} e la validazione falliva con <b>400 sistematico</b>: il gesto
     * centrale dell'area coach non ha mai funzionato. Ora la data è imposta dal server e una data futura
     * nel corpo è semplicemente ignorata, come già accadeva per il {@code coach}.
     */
    @Test
    void coach_validating_from_a_future_seance_is_created_and_date_is_today() throws Exception {
        Dog rex = createDog();
        reserve(createCourse(coachA, courseType), rex, ReservationStatus.CONFIRMED);

        String futureDate = LocalDate.now().plusDays(60).toString();
        postAcquiredSkill(rex.getId(), assis.getId(), null, coachAToken, futureDate)
                .andExpect(status().isCreated());

        AcquiredSkill saved = acquiredSkillDao
                .findById(new AcquiredSkill.Key(rex.getId(), assis.getId())).orElseThrow();
        assertThat(saved.getAcquisitionDate())
                .as("la data d'acquisizione è quella della validazione (oggi), non quella inviata dal client")
                .isEqualTo(LocalDate.now());
    }

    /** Il payload reale del frontend dopo il passaggio a data server-owned: nessun campo data. */
    @Test
    void coach_validating_without_acquisition_date_in_body_is_created() throws Exception {
        Dog rex = createDog();
        reserve(createCourse(coachA, courseType), rex, ReservationStatus.CONFIRMED);

        postAcquiredSkill(rex.getId(), assis.getId(), null, coachAToken, null)
                .andExpect(status().isCreated());

        AcquiredSkill saved = acquiredSkillDao
                .findById(new AcquiredSkill.Key(rex.getId(), assis.getId())).orElseThrow();
        assertThat(saved.getAcquisitionDate()).isEqualTo(LocalDate.now());
    }

    /**
     * Il percorso admin conserva la registrazione <b>retroattiva</b>: è la ragione per cui esiste (l'admin
     * registra chi ha validato e quando). La data del corpo è onorata, non sovrascritta.
     */
    @Test
    void admin_acquisition_date_from_body_is_honoured() throws Exception {
        Dog rex = createDog();
        LocalDate lastMonth = LocalDate.now().minusMonths(1);

        postAcquiredSkill(rex.getId(), assis.getId(), coachB.getId(), adminToken, lastMonth.toString())
                .andExpect(status().isCreated());

        AcquiredSkill saved = acquiredSkillDao
                .findById(new AcquiredSkill.Key(rex.getId(), assis.getId())).orElseThrow();
        assertThat(saved.getAcquisitionDate()).isEqualTo(lastMonth);
    }

    /** Sul percorso admin la data resta un dato del corpo, quindi resta vincolata: mai nel futuro. */
    @Test
    void admin_with_future_acquisition_date_is_bad_request() throws Exception {
        Dog rex = createDog();

        postAcquiredSkill(rex.getId(), assis.getId(), coachB.getId(), adminToken,
                LocalDate.now().plusDays(1).toString())
                .andExpect(status().isBadRequest());
        assertThat(acquiredSkillDao.findById(new AcquiredSkill.Key(rex.getId(), assis.getId())))
                .isEmpty();
    }

    /** E resta obbligatoria: l'admin non ha un «ora» implicito da cui dedurla. */
    @Test
    void admin_without_acquisition_date_is_bad_request() throws Exception {
        Dog rex = createDog();

        postAcquiredSkill(rex.getId(), assis.getId(), coachB.getId(), adminToken, null)
                .andExpect(status().isBadRequest());
        assertThat(acquiredSkillDao.findById(new AcquiredSkill.Key(rex.getId(), assis.getId())))
                .isEmpty();
    }

    // ---- 403: partecipazione assente / annullata / coach inattivo / membre ----

    @Test
    void coach_validating_dog_of_other_seance_is_forbidden() throws Exception {
        Dog rex = createDog();
        // rex ha partecipato solo a una séance di B: A non può validarlo
        reserve(createCourse(coachB, courseType), rex, ReservationStatus.CONFIRMED);

        postAcquiredSkill(rex.getId(), assis.getId(), null, coachAToken)
                .andExpect(status().isForbidden());
        assertThat(acquiredSkillDao.findById(new AcquiredSkill.Key(rex.getId(), assis.getId())))
                .isEmpty();
    }

    @Test
    void coach_validating_dog_with_only_cancelled_reservation_is_forbidden() throws Exception {
        Dog rex = createDog();
        // unica prenotazione sulla séance di A è CANCELLED: mai realmente partecipato
        reserve(createCourse(coachA, courseType), rex, ReservationStatus.CANCELLED);

        postAcquiredSkill(rex.getId(), assis.getId(), null, coachAToken)
                .andExpect(status().isForbidden());
        assertThat(acquiredSkillDao.findById(new AcquiredSkill.Key(rex.getId(), assis.getId())))
                .isEmpty();
    }

    @Test
    void inactive_coach_is_forbidden() throws Exception {
        Dog rex = createDog();
        reserve(createCourse(coachA, courseType), rex, ReservationStatus.CONFIRMED);
        // A viene ritirato: non valida più
        coachA.setStatus(CoachStatus.INACTIVE);
        coachDao.save(coachA);

        postAcquiredSkill(rex.getId(), assis.getId(), null, coachAToken)
                .andExpect(status().isForbidden());
    }

    @Test
    void member_is_forbidden() throws Exception {
        Dog rex = createDog();
        reserve(createCourse(coachA, courseType), rex, ReservationStatus.CONFIRMED);

        postAcquiredSkill(rex.getId(), assis.getId(), coachA.getId(), memberToken)
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymous_is_unauthorized() throws Exception {
        Dog rex = createDog();
        mockMvc.perform(post("/acquired-skill")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(rex.getId(), assis.getId(), null)))
                .andExpect(status().isUnauthorized());
    }

    // ---- 409: doppione ----

    @Test
    void duplicate_pair_is_conflict() throws Exception {
        Dog rex = createDog();
        reserve(createCourse(coachA, courseType), rex, ReservationStatus.CONFIRMED);

        postAcquiredSkill(rex.getId(), assis.getId(), null, coachAToken)
                .andExpect(status().isCreated());
        // seconda validazione della stessa coppia (dog, skill) → 409
        postAcquiredSkill(rex.getId(), assis.getId(), null, coachAToken)
                .andExpect(status().isConflict());
    }

    // ---- admin invariato ----

    @Test
    void admin_can_still_validate() throws Exception {
        Dog rex = createDog();
        // l'admin non ha bisogno della partecipazione: designa il coach nel body
        postAcquiredSkill(rex.getId(), assis.getId(), coachB.getId(), adminToken)
                .andExpect(status().isCreated());

        AcquiredSkill saved = acquiredSkillDao
                .findById(new AcquiredSkill.Key(rex.getId(), assis.getId())).orElseThrow();
        assertThat(saved.getCoach().getId()).isEqualTo(coachB.getId());
    }

    // ---- effetto di dominio: sblocca la prenotazione (6° check di BookingPolicy) ----

    @Test
    void validating_required_skill_unblocks_booking() throws Exception {
        Dog rex = createDog();
        // partecipazione di rex a una séance di A (senza requisiti) → A potrà validare
        reserve(createCourse(coachA, courseType), rex, ReservationStatus.CONFIRMED);

        // corso che ESIGE la competenza "Assis"
        CourseType advancedType = createCourseType("Perfectionnement", 0, null, assis);
        Course advanced = createCourse(coachA, advancedType);

        // prima della validazione: MISSING_REQUIRED_SKILLS → 422
        book(advanced.getId(), rex.getId(), memberToken)
                .andExpect(status().isUnprocessableEntity());

        // il coach valida la competenza richiesta
        postAcquiredSkill(rex.getId(), assis.getId(), null, coachAToken)
                .andExpect(status().isCreated());

        // ora la stessa prenotazione passa → 201
        book(advanced.getId(), rex.getId(), memberToken)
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

    private CourseType createCourseType(String name, Integer ageMin, Integer ageMax, Skill... required) {
        CourseType type = new CourseType();
        type.setName(name);
        type.setDescription("desc");
        type.setAgeMin(ageMin);
        type.setAgeMax(ageMax);
        for (Skill s : required) {
            type.getRequiredSkills().add(s);
        }
        return courseTypeDao.save(type);
    }

    private Skill createSkill(String name) {
        Skill skill = new Skill();
        skill.setName(name);
        return skillDao.save(skill);
    }

    private Course createCourse(Coach coach, CourseType type) {
        Course course = new Course();
        course.setDate(LocalDate.now().plusDays(7));
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(1);
        course.setMaxParticipants(8);
        course.setCoach(coach);
        course.setCourseType(type);
        return courseDao.save(course);
    }

    private Dog createDog() {
        Dog dog = new Dog();
        dog.setName("Rex");
        dog.setSex(Sex.MALE);
        dog.setDateOfBirth(LocalDate.now().minusYears(2));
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

    /** Corpo di POST /acquired-skill; se {@code coachId} è null il campo coach è omesso. */
    private String body(int dogId, int skillId, Integer coachId) {
        return body(dogId, skillId, coachId, LocalDate.now().toString());
    }

    /**
     * Come sopra, ma con la {@code acquisitionDate} scelta dal chiamante; se {@code acquisitionDate} è
     * null il campo è <b>omesso</b> dal corpo (è il payload reale del frontend dopo il passaggio a
     * data server-owned).
     */
    private String body(int dogId, int skillId, Integer coachId, String acquisitionDate) {
        String coachPart = coachId == null ? "" : "\"coach\":{\"id\":%d},".formatted(coachId);
        String datePart = acquisitionDate == null
                ? "" : ",\"acquisitionDate\":\"%s\"".formatted(acquisitionDate);
        return """
                {%s"dog":{"id":%d},"skill":{"id":%d}%s}
                """.formatted(coachPart, dogId, skillId, datePart);
    }

    private ResultActions postAcquiredSkill(int dogId, int skillId, Integer coachId, String token)
            throws Exception {
        return postAcquiredSkill(dogId, skillId, coachId, token, LocalDate.now().toString());
    }

    private ResultActions postAcquiredSkill(int dogId, int skillId, Integer coachId, String token,
                                            String acquisitionDate) throws Exception {
        return mockMvc.perform(post("/acquired-skill")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(dogId, skillId, coachId, acquisitionDate)));
    }

    private ResultActions book(int courseId, int dogId, String token) throws Exception {
        return mockMvc.perform(post("/reservation")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"course":{"id":%d},"dog":{"id":%d}}
                        """.formatted(courseId, dogId)));
    }
}
