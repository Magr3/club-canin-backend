package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AcquiredSkillDao;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.BreedDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.dao.DogDao;
import org.mns.clubcaninbackend.dao.MessageDao;
import org.mns.clubcaninbackend.dao.MessageThreadDao;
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
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.model.ReservationStatus;
import org.mns.clubcaninbackend.model.Skill;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifica che una DELETE fisica su un'entità ancora referenziata torni un <b>409</b> informativo
 * (via {@code DataIntegrityExceptionHandler}) invece di un 500 opaco, e che una DELETE su una foglia
 * resti un <b>204</b>. Il body cita l'entità della richiesta e la tabella figlia bloccante in
 * francese, <b>mai</b> il messaggio SQL.
 *
 * <p><b>Non transazionale di proposito.</b> La violazione di FK scatta al commit della transazione di
 * {@code deleteById}: dev'essere quella <i>del controller</i>, durante la richiesta, così l'advice la
 * intercetti. Un {@code @Transactional} sul test farebbe rollback senza mai eseguire la DELETE (la FK
 * non verrebbe nemmeno controllata). Per questo la pulizia dei dati è manuale, in ordine FK-safe.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DeleteConflictControllerTest {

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
    @Autowired SkillDao skillDao;
    @Autowired AcquiredSkillDao acquiredSkillDao;
    @Autowired MessageDao messageDao;
    @Autowired MessageThreadDao messageThreadDao;

    private static final String PASSWORD = "password123";

    @BeforeEach
    void setUp() {
        cleanDatabase();
    }

    @AfterEach
    void tearDown() {
        cleanDatabase();
    }

    /** Test non transazionale: ogni riga scritta va rimossa a mano, dai figli verso i padri. */
    private void cleanDatabase() {
        reservationDao.deleteAll();
        acquiredSkillDao.deleteAll();
        messageDao.deleteAll();
        messageThreadDao.deleteAll();
        dogDao.deleteAll();
        courseDao.deleteAll();
        courseTypeDao.deleteAll();
        skillDao.deleteAll();
        breedDao.deleteAll();
        appUserDao.deleteAll();
    }

    @Test
    void deleting_a_dog_with_a_reservation_returns_409_citing_reservations() throws Exception {
        String token = registerAndLogin("proprietaire@test.fr");
        int dogId = createDog(token, "Rex", "2022-01-01");

        Course course = persistCourse();
        insertReservation(course.getId(), dogId);

        mockMvc.perform(delete("/dog/" + dogId).header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("le chien #" + dogId)))
                .andExpect(jsonPath("$.message").value(containsString("réservations")));
    }

    @Test
    void deleting_a_coach_referenced_by_a_course_returns_409_citing_courses() throws Exception {
        String adminToken = createAdminAndLogin("admin@club.fr");
        Coach coach = persistCoach("coach@club.fr");
        persistCourse(coach);

        mockMvc.perform(delete("/coach/" + coach.getId()).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("le coach #" + coach.getId())))
                .andExpect(jsonPath("$.message").value(containsString("cours")));
    }

    /**
     * Via residua (ticket 16): un coach <b>mai assegnato</b> (nessuna seance) resta cancellabile con
     * DELETE fisica → 204. Per un coach che ha lavorato la via d'uscita e' invece {@code INACTIVE}.
     */
    @Test
    void deleting_a_never_assigned_coach_returns_204() throws Exception {
        String adminToken = createAdminAndLogin("admin@club.fr");
        Coach coach = persistCoach("coach@club.fr");

        mockMvc.perform(delete("/coach/" + coach.getId()).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    /**
     * Il 409 da FK non distingue storico da futuro: un coach con una <b>sola seance passata</b> e'
     * tanto incancellabile quanto uno con l'agenda piena — proprio il limite che {@code INACTIVE}
     * supera (ticket 16). Qui si fissa il comportamento FK invariato.
     */
    @Test
    void deleting_a_coach_with_only_a_past_course_still_returns_409() throws Exception {
        String adminToken = createAdminAndLogin("admin@club.fr");
        Coach coach = persistCoach("coach@club.fr");

        Course past = new Course();
        past.setDate(LocalDate.now().minusMonths(1));
        past.setStartTime(LocalTime.of(9, 0));
        past.setEndTime(LocalTime.of(10, 0));
        past.setCourseStatus(CourseStatus.OPEN);
        past.setMinParticipants(1);
        past.setMaxParticipants(5);
        past.setCoach(coach);
        past.setCourseType(persistCourseType());
        courseDao.save(past);

        mockMvc.perform(delete("/coach/" + coach.getId()).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("le coach #" + coach.getId())))
                .andExpect(jsonPath("$.message").value(containsString("cours")));
    }

    @Test
    void deleting_an_acquired_skill_still_returns_204() throws Exception {
        String adminToken = createAdminAndLogin("admin@club.fr");
        String ownerToken = registerAndLogin("proprietaire@test.fr");
        int dogId = createDog(ownerToken, "Nala", "2022-01-01");

        Skill skill = persistSkill("Obéissance");
        Coach coach = persistCoach("coach@club.fr");
        AcquiredSkill acquired = new AcquiredSkill();
        acquired.setId(new AcquiredSkill.Key(dogId, skill.getId()));
        acquired.setDog(dogDao.findById(dogId).orElseThrow());
        acquired.setSkill(skill);
        acquired.setCoach(coach);
        acquired.setAcquisitionDate(LocalDate.now());
        acquiredSkillDao.save(acquired);

        mockMvc.perform(delete("/acquired-skill/" + dogId + "/" + skill.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    // ---- helper ----

    private String registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","email":"%s","password":"%s","phoneNumber":"0612345678"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated());
        return login(email);
    }

    private String createAdminAndLogin(String email) throws Exception {
        AppUser admin = new AppUser();
        admin.setFirstName("Alice");
        admin.setLastName("Responsable");
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(PASSWORD));
        admin.setRegistrationDate(LocalDate.now());
        admin.setIsAdmin(true);
        appUserDao.save(admin);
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

    private int createDog(String token, String name, String dateOfBirth) throws Exception {
        Breed breed = new Breed();
        breed.setName("Labrador");
        breedDao.save(breed);

        MvcResult result = mockMvc.perform(post("/dog")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","sex":"MALE","dateOfBirth":"%s","breed":{"id":%d}}
                                """.formatted(name, dateOfBirth, breed.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }

    private Coach persistCoach(String email) {
        Coach coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail(email);
        coach.setPassword("x");
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        return coachDao.save(coach);
    }

    private CourseType persistCourseType() {
        CourseType type = new CourseType();
        type.setName("Type");
        type.setDescription("Description du type de cours");
        type.setAgeMin(0);
        type.setAgeMax(null);
        return courseTypeDao.save(type);
    }

    private Skill persistSkill(String name) {
        Skill skill = new Skill();
        skill.setName(name);
        return skillDao.save(skill);
    }

    /** Corso con un coach dedicato (per i casi non focalizzati sul coach). */
    private Course persistCourse() {
        return persistCourse(persistCoach("coach-fixture@club.fr"));
    }

    private Course persistCourse(Coach coach) {
        Course course = new Course();
        course.setDate(LocalDate.now().plusMonths(1));
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(1);
        course.setMaxParticipants(5);
        course.setCoach(coach);
        course.setCourseType(persistCourseType());
        return courseDao.save(course);
    }

    private void insertReservation(int courseId, int dogId) {
        Reservation reservation = new Reservation();
        reservation.setId(new Reservation.Key(courseId, dogId));
        reservation.setCourse(courseDao.findById(courseId).orElseThrow());
        reservation.setDog(dogDao.findById(dogId).orElseThrow());
        reservation.setReservationStatus(ReservationStatus.CONFIRMED);
        reservation.setMadeAt(LocalDateTime.now());
        reservationDao.save(reservation);
    }
}
