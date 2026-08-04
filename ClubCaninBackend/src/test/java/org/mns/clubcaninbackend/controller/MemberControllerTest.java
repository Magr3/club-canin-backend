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

    // ---- unicita' dell'email in create: 409, non 500 ----

    /**
     * <b>Il difetto.</b> {@code POST /member} non verificava l'unicita' dell'email (a differenza di
     * {@code POST /api/auth/register}), quindi la violazione dell'indice UNIQUE su {@code app_user.email}
     * risaliva come {@code DataIntegrityViolationException} che il {@code DataIntegrityExceptionHandler}
     * <b>rilancia</b> deliberatamente per le violazioni non-FK &rarr; <b>500</b>. Il formulaire admin ha da
     * sempre un ramo {@code 409} «email deja utilisee» che restava <b>codice morto</b>, e l'admin leggeva un
     * generico «La creation a echoue» con uno stack in console. Ripetere un'email e' l'errore piu' probabile
     * di una demo.
     */
    @Test
    void creating_a_member_with_an_existing_email_is_conflict_not_server_error() throws Exception {
        // owner@club.fr esiste gia' (creato nel setUp)
        mockMvc.perform(post("/member")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jean","lastName":"Doublon","email":"owner@club.fr",
                                 "phoneNumber":"0600000000","password":"password123"}
                                """))
                .andExpect(status().isConflict());

        // Nessuna scrittura: il socio esistente resta l'unico su quell'email, col suo nome.
        assertThat(findMemberByEmail("owner@club.fr").getLastName()).isEqualTo("Curie");
    }

    /**
     * Ticket 50 : il 409 <b>non e' nudo</b>, porta il suo {@code {message}}. Il difetto era doppio e sui due
     * lati della linea — il server non diceva la causa (409 senza corpo) e il frontend la indovinava
     * <b>male</b>, annunciando «deja utilisee par un autre <i>adherent</i>» mentre il controllo e' su
     * <b>tutti</b> gli AppUser. Il caso qui sotto e' proprio quello in cui il testo vecchio era falso: la
     * collisione viene da un <b>coach</b>. Il messaggio dice «un autre compte» — il tipo di account non e'
     * dato al chiamante, e non gli serve: gli serve sapere dove NON cercare.
     */
    @Test
    void email_conflict_carries_its_cause_and_does_not_name_a_member() throws Exception {
        mockMvc.perform(post("/member")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jean","lastName":"Neuf","email":"coach@club.fr",
                                 "phoneNumber":"0600000000","password":"password123"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Cette adresse email est déjà utilisée par un autre compte."));
    }

    /**
     * L'unicita' e' su <b>tutti</b> gli AppUser, non per sottotipo: l'email di un coach non e' riutilizzabile
     * per un socio. Per questo il controllo va su {@code AppUserDao}, non su {@code MemberDao}.
     */
    @Test
    void creating_a_member_with_an_existing_coach_email_is_conflict() throws Exception {
        mockMvc.perform(post("/member")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jean","lastName":"Doublon","email":"coach@club.fr",
                                 "phoneNumber":"0600000000","password":"password123"}
                                """))
                .andExpect(status().isConflict());
    }

    // ---- 41a: memberStatus e' server-owned (forzato ad ACTIVE in create, come isAdmin) ----

    /**
     * Difetto A (integrita', 41): lo stato nel body e' <b>ignorato</b>. Un client che fa POST /member con
     * {@code memberStatus: BANNED} — scavalcando il form — non crea un socio bannato: il controller forza ACTIVE.
     * Prima del fix la create persisteva lo stato del body (asimmetria con {@code isAdmin} gia' forzato a false).
     */
    @Test
    void post_member_ignora_lo_stato_dal_body_e_forza_active() throws Exception {
        mockMvc.perform(post("/member")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jean","lastName":"Valjean","email":"banni@club.fr",
                                 "phoneNumber":"0600000000","password":"password123","memberStatus":"BANNED"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberStatus").value("ACTIVE"));

        Member saved = findMemberByEmail("banni@club.fr");
        assertThat(saved.getMemberStatus()).isEqualTo(MemberStatus.ACTIVE);
    }

    /**
     * Difetto B (funzionale, 41 — gemello del 38): il payload che il FE 37d invia <b>davvero</b>
     * ({@code CreateMemberPayload}: firstName/lastName/email/phoneNumber/password, <b>senza</b> memberStatus)
     * deve dare 201, non 400. Prima del fix {@code @NotNull(OnCreate)} su memberStatus lo rifiutava — mascherato
     * dai Vitest FE che mockano l'HTTP. Con {@code @NotNull} solo su OnUpdate + il forcing, il socio nasce ACTIVE.
     */
    @Test
    void post_member_col_payload_reale_del_frontend_senza_stato_da_201_e_active() throws Exception {
        mockMvc.perform(post("/member")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Sophie","lastName":"Laurent","email":"nouvelle@club.fr",
                                 "phoneNumber":"0612345678","password":"password123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberStatus").value("ACTIVE"));

        Member saved = findMemberByEmail("nouvelle@club.fr");
        assertThat(saved.getMemberStatus()).isEqualTo(MemberStatus.ACTIVE);
    }

    private Member findMemberByEmail(String email) {
        return memberDao.findAll().stream()
                .filter(m -> email.equals(m.getEmail()))
                .findFirst()
                .orElseThrow();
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

        // Body 200: 3 posti liberati (le 2 future + oggi); la passata non conta.
        assertThat(suspend(owner.getId(), "SUSPENDED")).isEqualTo(3);

        // Le 3 non consumate annullate, la passata resta CONFIRMED (storia).
        assertThat(statusOf(future1)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(future2)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(today)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(past)).isEqualTo(ReservationStatus.CONFIRMED);

        // freePlaces: +1 sui 3 corsi non-passati (8 su 8). Il posto liberato conferma l'annullamento
        // via una superficie osservabile. La séance passata non compare nel catalogo pubblico (mostra
        // solo le future, ticket 22): il suo posto NON liberato è già asserito sopra (past resta
        // CONFIRMED, riga 148), non serve — né è possibile — riverificarlo dal catalogo.
        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                .andExpect(freePlaces(future1).value(8))
                .andExpect(freePlaces(future2).value(8))
                .andExpect(freePlaces(today).value(8));
    }

    // ---- BANNED: stesso effetto sulle non consumate ----

    @Test
    void ban_cancels_upcoming_like_suspension() throws Exception {
        Course future = createCourse(LocalDate.now().plusDays(10));
        Course past = createCourse(LocalDate.now().minusDays(10));
        reserve(future, ReservationStatus.CONFIRMED);
        reserve(past, ReservationStatus.CONFIRMED);

        assertThat(suspend(owner.getId(), "BANNED")).isEqualTo(1);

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

        // Solo oggi conta: yesterday e gia consumata.
        assertThat(suspend(owner.getId(), "SUSPENDED")).isEqualTo(1);

        assertThat(statusOf(today)).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(statusOf(yesterday)).isEqualTo(ReservationStatus.CONFIRMED);
    }

    // ---- riattivazione: nessun ripristino ----

    @Test
    void reactivation_does_not_restore_cancelled_reservations() throws Exception {
        Course future = createCourse(LocalDate.now().plusDays(10));
        reserve(future, ReservationStatus.CONFIRMED);
        assertThat(suspend(owner.getId(), "SUSPENDED")).isEqualTo(1);
        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CANCELLED);

        // ACTIVE non ricrea le iscrizioni: restano CANCELLED (il membre riprenota se c'e posto);
        // la riattivazione non e una cascata -> 0 posti liberati.
        assertThat(suspend(owner.getId(), "ACTIVE")).isZero();
        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CANCELLED);
    }

    // ---- nessuna regressione ACTIVE -> ACTIVE ----

    @Test
    void active_to_active_update_does_not_touch_reservations() throws Exception {
        Course future = createCourse(LocalDate.now().plusDays(10));
        reserve(future, ReservationStatus.CONFIRMED);

        // L'admin modifica solo l'anagrafica di un membre attivo (resta ACTIVE): 200, 0 liberati.
        mockMvc.perform(put("/member/" + owner.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marianne","lastName":"Curie","memberStatus":"ACTIVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.cancelledReservations").value(0));

        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CONFIRMED);
    }

    // ---- idempotenza: ri-sospendere e un no-op ----

    @Test
    void re_suspending_is_idempotent_no_op() throws Exception {
        Course future = createCourse(LocalDate.now().plusDays(10));
        reserve(future, ReservationStatus.CONFIRMED);
        assertThat(suspend(owner.getId(), "SUSPENDED")).isEqualTo(1);
        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CANCELLED);

        // Seconda sospensione: la query non trova prenotazioni attive -> 0 liberati (idempotenza).
        assertThat(suspend(owner.getId(), "SUSPENDED")).isZero();
        assertThat(statusOf(future)).isEqualTo(ReservationStatus.CANCELLED);
        mockMvc.perform(get("/course/catalogue"))
                .andExpect(status().isOk())
                .andExpect(freePlaces(future).value(8));
    }

    // ---- canary: il body 200 non trapela il grafo Member ----

    @Test
    void update_response_exposes_only_id_status_and_count_not_member_graph() throws Exception {
        Course future = createCourse(LocalDate.now().plusDays(10));
        reserve(future, ReservationStatus.CONFIRMED);

        mockMvc.perform(put("/member/" + owner.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","memberStatus":"SUSPENDED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(owner.getId()))
                .andExpect(jsonPath("$.memberStatus").value("SUSPENDED"))
                .andExpect(jsonPath("$.cancelledReservations").value(1))
                // Nessun campo del grafo Member: niente email/password/anagrafica/prenotazioni.
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.firstName").doesNotExist())
                .andExpect(jsonPath("$.reservations").doesNotExist())
                .andExpect(jsonPath("$.dogs").doesNotExist());
    }

    // ---- helper ----

    /**
     * Esegue il {@code PUT /member/{id}} di transizione e ritorna il conteggio delle prenotazioni
     * annullate letto dal body 200 ({@code cancelledReservations}).
     */
    private int suspend(int memberId, String status) throws Exception {
        MvcResult result = mockMvc.perform(put("/member/" + memberId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","memberStatus":"%s"}
                                """.formatted(status)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(memberId))
                .andExpect(jsonPath("$.memberStatus").value(status))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("cancelledReservations").asInt();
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
