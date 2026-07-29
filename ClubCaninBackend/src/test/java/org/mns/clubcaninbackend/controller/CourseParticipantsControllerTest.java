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
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.AcquiredSkill;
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
 * Test d'integrazione sulla scheda séance del coach (GET /course/{id}/participants, casi d'uso
 * C3/C4): è il punto RGPD più pesante del progetto. Verifica lo scoping anti-IDOR (solo il coach
 * titolare legge), i soli partecipanti CONFIRMED, la projection a finalità dichiarata (nome cane +
 * età + note mediche di sicurezza + identità proprietario per la messaggeria + competenze acquisite)
 * e — canary — l'assenza di ogni dato oltre il necessario (recapiti del proprietario, grafo nudo).
 * Account creati via DAO + login sul profilo test (H2), come in {@code CoachPlanningControllerTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CourseParticipantsControllerTest {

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
    private Coach coachA;
    private Coach coachB;
    private CourseType courseType;
    private Member owner;
    private Breed breed;

    @BeforeEach
    void setUp() throws Exception {
        coachA = createCoach("coach-a@club.fr");
        coachAToken = login("coach-a@club.fr");
        coachB = createCoach("coach-b@club.fr");
        coachBToken = login("coach-b@club.fr");

        memberToken = registerAndLogin("member@club.fr");
        owner = (Member) appUserDao.findByEmail("member@club.fr").orElseThrow();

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

    // ---- successo: forma del payload, partecipanti CONFIRMED, competenze ----

    @Test
    void participants_returns_confirmed_only_with_dog_and_owner_cards() throws Exception {
        Course course = createCourse(coachA, LocalDate.of(2026, 8, 3), LocalTime.of(9, 0), 8);
        Dog rex = createDog("Rex", "Épaule sensible — éviter les sauts répétés");
        reserve(course, rex, ReservationStatus.CONFIRMED);
        Dog fido = createDog("Fido", null);
        reserve(course, fido, ReservationStatus.CONFIRMED);
        // Una CANCELLED ha liberato il posto: il cane annullato non compare.
        Dog ghost = createDog("Ghost", null);
        reserve(course, ghost, ReservationStatus.CANCELLED);

        getParticipants(course.getId(), coachAToken)
                .andExpect(status().isOk())
                // header della séance
                .andExpect(jsonPath("$.id").value(course.getId()))
                .andExpect(jsonPath("$.date").value("2026-08-03"))
                .andExpect(jsonPath("$.courseType.id").value(courseType.getId()))
                .andExpect(jsonPath("$.courseType.name").value("Adulte"))
                .andExpect(jsonPath("$.confirmedCount").value(2))
                .andExpect(jsonPath("$.maxParticipants").value(8))
                // 2 partecipanti CONFIRMED, ordinati per nome cane: Fido, Rex
                .andExpect(jsonPath("$.participants.length()").value(2))
                .andExpect(jsonPath("$.participants[0].name").value("Fido"))
                .andExpect(jsonPath("$.participants[1].name").value("Rex"))
                .andExpect(jsonPath("$.participants[1].dogId").value(rex.getId()))
                .andExpect(jsonPath("$.participants[1].sex").value("MALE"))
                .andExpect(jsonPath("$.participants[1].ageInMonths").isNumber())
                .andExpect(jsonPath("$.participants[1].breed.name").value("Berger"))
                // note mediche: presenti a finalità di sicurezza in sessione
                .andExpect(jsonPath("$.participants[1].medicalNotes")
                        .value("Épaule sensible — éviter les sauts répétés"))
                .andExpect(jsonPath("$.participants[0].medicalNotes").value(nullValue()))
                // proprietario: solo id/firstName/lastName (per la messaggeria), nessun recapito
                .andExpect(jsonPath("$.participants[1].owner.id").value(owner.getId()))
                .andExpect(jsonPath("$.participants[1].owner.firstName").value("Marie"))
                .andExpect(jsonPath("$.participants[1].owner.lastName").value("Curie"))
                // il cane annullato è assente
                .andExpect(content().string(not(containsString("Ghost"))));
    }

    @Test
    void participants_list_acquired_skills_of_each_dog() throws Exception {
        Course course = createCourse(coachA, LocalDate.of(2026, 8, 3), LocalTime.of(9, 0), 8);
        Dog rex = createDog("Rex", null);
        reserve(course, rex, ReservationStatus.CONFIRMED);

        Skill assis = createSkill("Assis");
        Skill couche = createSkill("Couché");
        acquire(rex, assis);
        acquire(rex, couche);

        getParticipants(course.getId(), coachAToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participants[0].acquiredSkills.length()").value(2))
                // ordinate per skillId: Assis (creata prima) poi Couché
                .andExpect(jsonPath("$.participants[0].acquiredSkills[0].skillId").value(assis.getId()))
                .andExpect(jsonPath("$.participants[0].acquiredSkills[0].name").value("Assis"))
                .andExpect(jsonPath("$.participants[0].acquiredSkills[1].skillId").value(couche.getId()))
                .andExpect(jsonPath("$.participants[0].acquiredSkills[1].name").value("Couché"));
    }

    @Test
    void participants_dog_without_skills_has_empty_list() throws Exception {
        Course course = createCourse(coachA, LocalDate.of(2026, 8, 3), LocalTime.of(9, 0), 8);
        reserve(course, createDog("Rex", null), ReservationStatus.CONFIRMED);

        getParticipants(course.getId(), coachAToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participants[0].acquiredSkills.length()").value(0));
    }

    @Test
    void participants_empty_seance_returns_empty_list() throws Exception {
        Course course = createCourse(coachA, LocalDate.of(2026, 8, 3), LocalTime.of(9, 0), 8);

        getParticipants(course.getId(), coachAToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount").value(0))
                .andExpect(jsonPath("$.participants.length()").value(0));
    }

    // ---- RGPD: canary anti-leak ----

    @Test
    void participants_never_leaks_owner_contact_or_raw_graph() throws Exception {
        Course course = createCourse(coachA, LocalDate.of(2026, 8, 3), LocalTime.of(9, 0), 8);
        reserve(course, createDog("Rex", null), ReservationStatus.CONFIRMED);

        getParticipants(course.getId(), coachAToken)
                .andExpect(status().isOk())
                // nessun recapito del proprietario, nessuna password
                .andExpect(jsonPath("$..email").doesNotExist())
                .andExpect(jsonPath("$..phoneNumber").doesNotExist())
                .andExpect(jsonPath("$..password").doesNotExist())
                // nessun grafo nudo Dog/Member: niente reservations/dogs/photo del proprietario
                .andExpect(jsonPath("$..reservations").doesNotExist())
                .andExpect(jsonPath("$.participants[0].owner.email").doesNotExist())
                .andExpect(jsonPath("$.participants[0].owner.phoneNumber").doesNotExist())
                .andExpect(content().string(not(containsString("member@club.fr"))))
                .andExpect(content().string(not(containsString("0612345678"))));
    }

    // ---- gating: solo il coach titolare ----

    @Test
    void participants_of_another_coach_seance_is_forbidden() throws Exception {
        // séance di A, richiesta da B: anti-IDOR → 403
        Course course = createCourse(coachA, LocalDate.of(2026, 8, 3), LocalTime.of(9, 0), 8);
        reserve(course, createDog("Rex", null), ReservationStatus.CONFIRMED);

        getParticipants(course.getId(), coachBToken).andExpect(status().isForbidden());
    }

    @Test
    void participants_for_member_is_forbidden() throws Exception {
        Course course = createCourse(coachA, LocalDate.of(2026, 8, 3), LocalTime.of(9, 0), 8);

        getParticipants(course.getId(), memberToken).andExpect(status().isForbidden());
    }

    @Test
    void participants_without_token_is_unauthorized() throws Exception {
        Course course = createCourse(coachA, LocalDate.of(2026, 8, 3), LocalTime.of(9, 0), 8);

        mockMvc.perform(get("/course/" + course.getId() + "/participants"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void participants_of_unknown_seance_is_not_found() throws Exception {
        getParticipants(999999, coachAToken).andExpect(status().isNotFound());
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

    private ResultActions getParticipants(int courseId, String token) throws Exception {
        return mockMvc.perform(get("/course/" + courseId + "/participants")
                .header("Authorization", "Bearer " + token));
    }

    private Course createCourse(Coach coach, LocalDate date, LocalTime startTime, int maxParticipants) {
        Course course = new Course();
        course.setDate(date);
        course.setStartTime(startTime);
        course.setEndTime(startTime.plusHours(1));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(1);
        course.setMaxParticipants(maxParticipants);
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

    private void acquire(Dog dog, Skill skill) {
        AcquiredSkill acquired = new AcquiredSkill();
        acquired.setId(new AcquiredSkill.Key(dog.getId(), skill.getId()));
        acquired.setDog(dog);
        acquired.setSkill(skill);
        acquired.setCoach(coachA);
        acquired.setAcquisitionDate(LocalDate.now());
        acquiredSkillDao.save(acquired);
    }
}
