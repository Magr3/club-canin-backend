package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'integrazione sui KPI del dashboard admin (GET /admin/stats, ticket 36): i 5 contatori su un
 * dataset noto, il caso denominatore-0 del taux, il gating (403 membre / 401 anonimo) e un <b>canary
 * «contare senza caricare»</b> — via statistiche Hibernate — che verifica che le entità contate
 * (Course/Dog/Reservation/Member) <b>non vengano materializzate</b> (COUNT/SUM, mai findAll: il vincolo
 * storico dell'hardening 02). Account creati via DAO + login (H2), come in
 * {@code AdminCourseListControllerTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminStatsControllerTest {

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
    @Autowired EntityManagerFactory entityManagerFactory;

    private static final String PASSWORD = "password123";
    // Date ancorate a today per distinguere dentro/fuori settimana ISO e passato/futuro in modo
    // deterministico (nessuna dipendenza dal vero "oggi").
    private static final LocalDate TODAY = LocalDate.now();
    private static final LocalDate WEEK_START = TODAY.with(DayOfWeek.MONDAY);
    private static final LocalDate WEEK_END = WEEK_START.plusDays(6);
    private static final LocalDate NEXT_WEEK = WEEK_END.plusDays(1);
    private static final LocalDate PAST = TODAY.minusDays(30);

    private String adminToken;
    private String memberToken;
    private Coach coach;
    private CourseType courseType;
    private Member owner;
    private Breed breed;
    private int dogCounter = 0;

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
        courseType.setName("Ecole du chiot");
        courseType.setDescription("Socialisation des chiots");
        courseType.setAgeMin(0);
        courseType.setAgeMax(5);
        courseTypeDao.save(courseType);

        breed = new Breed();
        breed.setName("Labrador");
        breedDao.save(breed);
    }

    // ---- successo: i 5 KPI su un dataset noto ----

    @Test
    void stats_returns_the_five_kpis_on_a_known_dataset() throws Exception {
        // Membres: owner (ACTIVE, da setUp) + 1 ACTIVE, 1 SUSPENDED, 1 BANNED -> adherentsActifs = 2.
        createMember("active2@club.fr", MemberStatus.ACTIVE);
        createMember("suspended@club.fr", MemberStatus.SUSPENDED);
        createMember("banned@club.fr", MemberStatus.BANNED);

        // Séance nella settimana ISO corrente (OPEN, future): entrano nel taux (scope future OPEN).
        Course inWeek1 = createCourse(TODAY, LocalTime.of(9, 0), 6, CourseStatus.OPEN);
        Course inWeek2 = createCourse(WEEK_END, LocalTime.of(10, 0), 4, CourseStatus.OPEN);
        // Séance futura ma FUORI settimana (OPEN): nel taux, non in seancesSemaine.
        Course nextWeek = createCourse(NEXT_WEEK, LocalTime.of(9, 0), 2, CourseStatus.OPEN);
        // Séance passata (COMPLETED): fuori da tutto tranne chiensInscrits (decoy "il passato non conta").
        Course past = createCourse(PAST, LocalTime.of(9, 0), 8, CourseStatus.COMPLETED);
        // Séance futura NON OPEN (CANCELLED): conta in reservationsAVenir ma NON nel taux (scope OPEN).
        Course futureCancelled = createCourse(NEXT_WEEK.plusDays(1), LocalTime.of(9, 0), 8, CourseStatus.CANCELLED);

        // Prenotazioni. Denominatore taux = maxParticipants delle 3 OPEN future = 6+4+2 = 12.
        reserve(inWeek1, ReservationStatus.CONFIRMED);
        reserve(inWeek1, ReservationStatus.CONFIRMED);
        reserve(inWeek1, ReservationStatus.CANCELLED);        // decoy: le CANCELLED non occupano
        reserve(inWeek2, ReservationStatus.CONFIRMED);
        // nextWeek: 0 prenotazioni -> numeratore taux = 2+1 = 3 -> taux = 3/12 = 0.25
        reserve(past, ReservationStatus.CONFIRMED);           // decoy: passata, fuori da reservationsAVenir e taux
        reserve(futureCancelled, ReservationStatus.CONFIRMED); // conta in reservationsAVenir, non nel taux

        // reservationsAVenir = CONFIRMED su séance date>=today = inWeek1(2) + inWeek2(1) + futureCancelled(1) = 4.
        // chiensInscrits = un cane per reserve() = 3 + 1 + 1 + 1 = 6.

        getStats(adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adherentsActifs").value(2))
                .andExpect(jsonPath("$.chiensInscrits").value(6))
                .andExpect(jsonPath("$.seancesSemaine").value(2))
                .andExpect(jsonPath("$.tauxRemplissage").value(0.25))
                .andExpect(jsonPath("$.reservationsAVenir").value(4));
    }

    @Test
    void active_count_excludes_suspended_and_banned() throws Exception {
        createMember("active2@club.fr", MemberStatus.ACTIVE);
        createMember("suspended@club.fr", MemberStatus.SUSPENDED);
        createMember("banned@club.fr", MemberStatus.BANNED);

        // owner (ACTIVE) + active2 = 2 ; suspended/banned esclusi.
        getStats(adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adherentsActifs").value(2));
    }

    // ---- edge: denominatore 0 -> taux 0 (nessuna divisione per zero) ----

    @Test
    void fill_rate_is_zero_when_no_open_upcoming_seance() throws Exception {
        // Nessuna séance in scope (future OPEN): solo una passata e una futura CANCELLED.
        createCourse(PAST, LocalTime.of(9, 0), 8, CourseStatus.OPEN);          // OPEN ma passata -> fuori scope
        createCourse(NEXT_WEEK, LocalTime.of(9, 0), 8, CourseStatus.CANCELLED); // futura ma non OPEN -> fuori scope

        getStats(adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tauxRemplissage").value(0.0));
    }

    // ---- seancesSemaine: le séance annullate della settimana non contano ----

    @Test
    void weekly_seances_count_excludes_cancelled() throws Exception {
        // Tre séance nella settimana ISO corrente: una OPEN, una COMPLETED (giorno già passato), una CANCELLED.
        createCourse(TODAY, LocalTime.of(9, 0), 8, CourseStatus.OPEN);
        createCourse(WEEK_START, LocalTime.of(10, 0), 8, CourseStatus.COMPLETED);
        createCourse(WEEK_END, LocalTime.of(11, 0), 8, CourseStatus.CANCELLED);

        // Solo le due che hanno luogo (OPEN + COMPLETED); l'annullata non gonfia il conteggio.
        getStats(adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seancesSemaine").value(2));
    }

    // ---- i KPI esclusi non compaiono (nessun alert/activité inventato) ----

    @Test
    void excluded_kpis_are_absent() throws Exception {
        getStats(adminToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adherentsActifs").exists())
                .andExpect(jsonPath("$.chiensInscrits").exists())
                .andExpect(jsonPath("$.seancesSemaine").exists())
                .andExpect(jsonPath("$.tauxRemplissage").exists())
                .andExpect(jsonPath("$.reservationsAVenir").exists())
                // alert e activité récente della maquette: nessun backend, non devono comparire.
                .andExpect(jsonPath("$.seancesSousSeuil").doesNotExist())
                .andExpect(jsonPath("$.seancesSansCoach").doesNotExist())
                .andExpect(jsonPath("$.reservationsEnAttente").doesNotExist())
                .andExpect(jsonPath("$.inscriptionsAVerifier").doesNotExist())
                .andExpect(jsonPath("$.activiteRecente").doesNotExist());
    }

    // ---- canary: contare senza caricare (COUNT/SUM, mai findAll) ----

    @Test
    void stats_never_materializes_the_counted_entities() throws Exception {
        // Dataset non banale, così un'eventuale findAll caricherebbe davvero delle righe.
        createMember("active2@club.fr", MemberStatus.ACTIVE);
        Course course = createCourse(TODAY, LocalTime.of(9, 0), 6, CourseStatus.OPEN);
        reserve(course, ReservationStatus.CONFIRMED);
        reserve(course, ReservationStatus.CONFIRMED);

        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();

        getStats(adminToken).andExpect(status().isOk());

        // Le query aggregate restituiscono scalari: nessuna entità contata deve essere idratata.
        assertThat(entityLoadCount(stats, Course.class)).isZero();
        assertThat(entityLoadCount(stats, Dog.class)).isZero();
        assertThat(entityLoadCount(stats, Reservation.class)).isZero();
        assertThat(entityLoadCount(stats, Member.class)).isZero();
    }

    // ---- gating ----

    @Test
    void member_is_forbidden() throws Exception {
        getStats(memberToken).andExpect(status().isForbidden());
    }

    @Test
    void anonymous_is_unauthorized() throws Exception {
        mockMvc.perform(get("/admin/stats")).andExpect(status().isUnauthorized());
    }

    // ---- helper ----

    /** Load count dell'entità dalle statistiche Hibernate; fallisce (non passa a vuoto) se il nome non è mappato. */
    private long entityLoadCount(Statistics stats, Class<?> entity) {
        String name = Arrays.stream(stats.getEntityNames())
                .filter(n -> n.equals(entity.getName()) || n.equals(entity.getSimpleName())
                        || n.endsWith("." + entity.getSimpleName()))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Entità non registrata nelle statistiche Hibernate: " + entity.getSimpleName()));
        return stats.getEntityStatistics(name).getLoadCount();
    }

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

    private Member createMember(String email, MemberStatus memberStatus) {
        Member member = new Member();
        member.setFirstName("Marc");
        member.setLastName("Dupont");
        member.setEmail(email);
        member.setPassword(passwordEncoder.encode(PASSWORD));
        member.setRegistrationDate(LocalDate.now());
        member.setIsAdmin(false);
        member.setMemberStatus(memberStatus);
        return memberDao.save(member);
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

    private ResultActions getStats(String token) throws Exception {
        return mockMvc.perform(get("/admin/stats").header("Authorization", "Bearer " + token));
    }

    private Course createCourse(LocalDate date, LocalTime startTime, int maxParticipants, CourseStatus status) {
        Course course = new Course();
        course.setDate(date);
        course.setStartTime(startTime);
        course.setEndTime(startTime.plusHours(1));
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
}
