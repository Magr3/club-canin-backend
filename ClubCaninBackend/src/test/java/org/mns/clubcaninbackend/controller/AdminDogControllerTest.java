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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'integrazione sulla superficie cani dell'admin (ticket 33): lista ({@code GET /dog/list},
 * maquette 11) e fiche ({@code GET /dog/detail/{id}}, maquette 11b). Verifica: la projection a
 * finalità dichiarata (gestione amministrativa) — in lista solo l'identità del proprietario, in fiche
 * anche i recapiti (scelta esplicita, a differenza del ticket 19); {@code medicalNotes} incluse;
 * historique des cours con lo stato séance; competenze acquisite {@code {skillId, name,
 * acquisitionDate}} (mai commenti liberi, ADR-0005); il gating {@code @IsAdmin} (403 membre, 401
 * anonimo); 404 su cane inesistente; e — canary — l'assenza di {@code password} e del grafo nudo.
 * Account creati via DAO + login (H2), come in {@code AdminCourseListControllerTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminDogControllerTest {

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

    private String adminToken;
    private String memberToken;
    private Coach coach;
    private CourseType courseType;
    private Member owner;
    private Breed breed;

    @BeforeEach
    void setUp() throws Exception {
        coach = createCoach("coach@club.fr");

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
        courseType.setName("Adulte");
        courseType.setDescription("Cours adulte");
        courseType.setAgeMin(24);
        courseType.setAgeMax(null);
        courseTypeDao.save(courseType);

        breed = new Breed();
        breed.setName("Berger");
        breedDao.save(breed);
    }

    // ---- lista: forma, ordinamento, minimizzazione ----

    @Test
    void list_returns_all_dogs_with_item_fields() throws Exception {
        createDog("Rex", "Épaule sensible");
        createDog("Fido", null);

        getList(adminToken)
                .andExpect(status().isOk())
                // 2 cani, ordinati per nome: Fido poi Rex
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Fido"))
                .andExpect(jsonPath("$[1].name").value("Rex"))
                .andExpect(jsonPath("$[1].sex").value("MALE"))
                .andExpect(jsonPath("$[1].ageInMonths").isNumber())
                .andExpect(jsonPath("$[1].breed.name").value("Berger"))
                // note mediche incluse (gestione); null serializzato quando assenti
                .andExpect(jsonPath("$[1].medicalNotes").value("Épaule sensible"))
                .andExpect(jsonPath("$[0].medicalNotes").value(nullValue()))
                // proprietario: solo identità, per il link alla fiche
                .andExpect(jsonPath("$[1].owner.id").value(owner.getId()))
                .andExpect(jsonPath("$[1].owner.firstName").value("Marie"))
                .andExpect(jsonPath("$[1].owner.lastName").value("Curie"));
    }

    @Test
    void list_owner_has_no_contacts_and_no_raw_graph() throws Exception {
        createDog("Rex", null);

        getList(adminToken)
                .andExpect(status().isOk())
                // in lista nessun recapito del proprietario (restano alla fiche)
                .andExpect(jsonPath("$[0].owner.email").doesNotExist())
                .andExpect(jsonPath("$[0].owner.phoneNumber").doesNotExist())
                .andExpect(jsonPath("$..email").doesNotExist())
                .andExpect(jsonPath("$..password").doesNotExist())
                .andExpect(jsonPath("$..reservations").doesNotExist())
                .andExpect(jsonPath("$..dogs").doesNotExist())
                .andExpect(content().string(not(containsString("member@club.fr"))));
    }

    // ---- fiche: informations, proprietario coi recapiti, historique, competenze ----

    @Test
    void detail_returns_dog_with_owner_contacts_history_and_skills() throws Exception {
        Dog rex = createDog("Rex", "Suivi vétérinaire en cours");

        Course course = createCourse(LocalDate.of(2026, 8, 3), CourseStatus.OPEN);
        reserve(course, rex, ReservationStatus.CONFIRMED);

        Skill assis = createSkill("Assis");
        Skill couche = createSkill("Couché");
        acquire(rex, couche, LocalDate.of(2026, 6, 2));
        acquire(rex, assis, LocalDate.of(2026, 6, 1));

        getDetail(rex.getId(), adminToken)
                .andExpect(status().isOk())
                // informations
                .andExpect(jsonPath("$.id").value(rex.getId()))
                .andExpect(jsonPath("$.name").value("Rex"))
                .andExpect(jsonPath("$.breed.name").value("Berger"))
                .andExpect(jsonPath("$.sex").value("MALE"))
                .andExpect(jsonPath("$.dateOfBirth").value("2023-01-01"))
                .andExpect(jsonPath("$.ageInMonths").isNumber())
                .andExpect(jsonPath("$.medicalNotes").value("Suivi vétérinaire en cours"))
                // proprietario: qui i recapiti sono inclusi (scelta esplicita — guichet admin)
                .andExpect(jsonPath("$.owner.id").value(owner.getId()))
                .andExpect(jsonPath("$.owner.firstName").value("Marie"))
                .andExpect(jsonPath("$.owner.lastName").value("Curie"))
                .andExpect(jsonPath("$.owner.email").value("member@club.fr"))
                .andExpect(jsonPath("$.owner.phoneNumber").value("0612345678"))
                // historique des cours: la séance con lo stato séance e il nome del coach
                .andExpect(jsonPath("$.courseHistory.length()").value(1))
                .andExpect(jsonPath("$.courseHistory[0].courseId").value(course.getId()))
                .andExpect(jsonPath("$.courseHistory[0].date").value("2026-08-03"))
                .andExpect(jsonPath("$.courseHistory[0].courseTypeName").value("Adulte"))
                .andExpect(jsonPath("$.courseHistory[0].coach.firstName").value("Sophie"))
                .andExpect(jsonPath("$.courseHistory[0].coach.lastName").value("Martin"))
                .andExpect(jsonPath("$.courseHistory[0].courseStatus").value("OPEN"))
                .andExpect(jsonPath("$.courseHistory[0].reservationStatus").value("CONFIRMED"))
                // competenze acquisite: {skillId, name, acquisitionDate}, ordinate per skillId
                .andExpect(jsonPath("$.acquiredSkills.length()").value(2))
                .andExpect(jsonPath("$.acquiredSkills[0].skillId").value(assis.getId()))
                .andExpect(jsonPath("$.acquiredSkills[0].name").value("Assis"))
                .andExpect(jsonPath("$.acquiredSkills[0].acquisitionDate").value("2026-06-01"))
                .andExpect(jsonPath("$.acquiredSkills[1].skillId").value(couche.getId()))
                .andExpect(jsonPath("$.acquiredSkills[1].name").value("Couché"));
    }

    @Test
    void detail_history_distinguishes_cancelled_from_attended_on_completed_seance() throws Exception {
        Dog rex = createDog("Rex", null);
        // due séance regolarmente svolte (COMPLETED): a una il cane ha PARTECIPATO, all'altra ha
        // DISDETTO. Senza reservationStatus sarebbero indistinguibili (stesso courseStatus).
        Course attended = createCourse(LocalDate.of(2026, 6, 1), CourseStatus.COMPLETED);
        reserve(attended, rex, ReservationStatus.CONFIRMED);
        Course cancelled = createCourse(LocalDate.of(2026, 6, 8), CourseStatus.COMPLETED);
        reserve(cancelled, rex, ReservationStatus.CANCELLED);

        getDetail(rex.getId(), adminToken)
                .andExpect(status().isOk())
                // la disdetta NON è filtrata: entrambe compaiono, ordinate per data
                .andExpect(jsonPath("$.courseHistory.length()").value(2))
                // séance svolta a cui il cane ha partecipato
                .andExpect(jsonPath("$.courseHistory[0].courseId").value(attended.getId()))
                .andExpect(jsonPath("$.courseHistory[0].courseStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.courseHistory[0].reservationStatus").value("CONFIRMED"))
                // séance ugualmente svolta ma disdetta dal cane: stesso courseStatus, stato prenotazione diverso
                .andExpect(jsonPath("$.courseHistory[1].courseId").value(cancelled.getId()))
                .andExpect(jsonPath("$.courseHistory[1].courseStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.courseHistory[1].reservationStatus").value("CANCELLED"));
    }

    @Test
    void detail_dog_without_notes_or_activity_has_null_notes_and_empty_lists() throws Exception {
        Dog fido = createDog("Fido", null);

        getDetail(fido.getId(), adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.medicalNotes").value(nullValue()))
                .andExpect(jsonPath("$.courseHistory.length()").value(0))
                .andExpect(jsonPath("$.acquiredSkills.length()").value(0));
    }

    @Test
    void detail_never_leaks_password_or_raw_graph_or_microchip() throws Exception {
        Dog rex = createDog("Rex", null);
        Course course = createCourse(LocalDate.of(2026, 8, 3), CourseStatus.OPEN);
        reserve(course, rex, ReservationStatus.CONFIRMED);

        getDetail(rex.getId(), adminToken)
                .andExpect(status().isOk())
                // nessuna password, nessun grafo nudo owner.dogs/reservations
                .andExpect(jsonPath("$..password").doesNotExist())
                .andExpect(jsonPath("$.owner.dogs").doesNotExist())
                .andExpect(jsonPath("$.owner.reservations").doesNotExist())
                // Puce/microchip non modellato → assente dal payload
                .andExpect(jsonPath("$.puce").doesNotExist())
                .andExpect(jsonPath("$.microchip").doesNotExist())
                // nessun commento libero del coach: solo competenze
                .andExpect(jsonPath("$..comment").doesNotExist());
    }

    @Test
    void detail_of_unknown_dog_is_not_found() throws Exception {
        getDetail(999999, adminToken).andExpect(status().isNotFound());
    }

    // ---- gating @IsAdmin ----

    @Test
    void list_for_member_is_forbidden() throws Exception {
        getList(memberToken).andExpect(status().isForbidden());
    }

    @Test
    void list_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/dog/list")).andExpect(status().isUnauthorized());
    }

    @Test
    void detail_for_member_is_forbidden() throws Exception {
        Dog rex = createDog("Rex", null);
        getDetail(rex.getId(), memberToken).andExpect(status().isForbidden());
    }

    @Test
    void detail_without_token_is_unauthorized() throws Exception {
        Dog rex = createDog("Rex", null);
        mockMvc.perform(get("/dog/detail/" + rex.getId())).andExpect(status().isUnauthorized());
    }

    // ---- canary: lo scoping owner del socio resta intatto ----

    @Test
    void member_dog_endpoints_are_unaffected() throws Exception {
        // il socio continua a leggere i propri cani su GET /dog (nessuna regressione dello scoping)
        createDog("Rex", null);
        mockMvc.perform(get("/dog").header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Rex"));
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

    private ResultActions getList(String token) throws Exception {
        return mockMvc.perform(get("/dog/list").header("Authorization", "Bearer " + token));
    }

    private ResultActions getDetail(int id, String token) throws Exception {
        return mockMvc.perform(get("/dog/detail/" + id).header("Authorization", "Bearer " + token));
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

    private Dog createDog(String name, String medicalNotes) {
        Dog dog = new Dog();
        dog.setName(name);
        dog.setSex(Sex.MALE);
        dog.setDateOfBirth(LocalDate.of(2023, 1, 1));
        dog.setMedicalNotes(medicalNotes);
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

    private Skill createSkill(String name) {
        Skill skill = new Skill();
        skill.setName(name);
        return skillDao.save(skill);
    }

    private void acquire(Dog dog, Skill skill, LocalDate date) {
        AcquiredSkill acquired = new AcquiredSkill();
        acquired.setId(new AcquiredSkill.Key(dog.getId(), skill.getId()));
        acquired.setDog(dog);
        acquired.setSkill(skill);
        acquired.setCoach(coach);
        acquired.setAcquisitionDate(date);
        acquiredSkillDao.save(acquired);
    }
}
