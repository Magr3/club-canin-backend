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
import org.mns.clubcaninbackend.dao.MessageDao;
import org.mns.clubcaninbackend.dao.MessageThreadDao;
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
import org.mns.clubcaninbackend.model.MessageThread;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test della messaggistica: chi può scrivere a chi, rubrica del coach limitata ai suoi allievi,
 * conversazioni di altri (403), inesistenti (404), senza token (401), e il flag hasNew.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MessageControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired CoachDao coachDao;
    @Autowired MemberDao memberDao;
    @Autowired BreedDao breedDao;
    @Autowired DogDao dogDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired CourseDao courseDao;
    @Autowired ReservationDao reservationDao;
    @Autowired MessageDao messageDao;
    @Autowired MessageThreadDao threadDao;

    private String tokenMemberA;
    private String tokenMemberB;
    private Member memberA;
    private Member memberB;
    private Coach coach;
    private String tokenCoach;
    private AppUser canonicalAdmin;
    private AppUser secondaryAdmin;

    @BeforeEach
    void setUp() throws Exception {
        tokenMemberA = registerAndLogin("Jean", "Dupont", "member-a@test.fr");
        tokenMemberB = registerAndLogin("Paul", "Petit", "member-b@test.fr");
        memberA = (Member) appUserDao.findByEmail("member-a@test.fr").orElseThrow();
        memberB = (Member) appUserDao.findByEmail("member-b@test.fr").orElseThrow();

        coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach@club.fr");
        coach.setPassword(passwordEncoder.encode("password123"));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coach = coachDao.save(coach);
        tokenCoach = login("coach@club.fr");

        // L'admin canonico e' risolto per email = admin@club.fr (application.properties).
        canonicalAdmin = createAdmin("Admin", "Principal", "admin@club.fr");
        secondaryAdmin = createAdmin("Admin", "Adjoint", "admin2@club.fr");
    }

    // ---- matrice destinatari ----

    @Test
    void member_contacts_show_coach_and_single_administration_never_other_members() throws Exception {
        mockMvc.perform(get("/contacts").header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.role=='MEMBER')]").isEmpty())          // nessun altro socio
                .andExpect(jsonPath("$[?(@.role=='ADMIN')]", hasSize(1)))          // una sola voce Administration
                .andExpect(jsonPath("$[?(@.role=='ADMIN')].displayName",
                        hasItem("Club Canin (Administration)")))
                .andExpect(jsonPath("$[?(@.role=='COACH')].displayName", hasItem("Sophie Martin")));
    }

    @Test
    void first_message_to_coach_creates_thread_then_reuses_it() throws Exception {
        // Il primo messaggio crea la conversazione: 201 con threadId e messaggio.
        MvcResult first = sendToRecipient(tokenMemberA, coach.getId(), "Bonjour")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.threadId").exists())
                .andExpect(jsonPath("$.message.content").value("Bonjour"))
                .andExpect(jsonPath("$.message.mine").value(true))
                .andExpect(jsonPath("$.message.senderName").value("Jean Dupont"))
                .andReturn();
        int threadId = objectMapper.readTree(first.getResponse().getContentAsString())
                .get("threadId").asInt();

        // Un secondo POST /messages alla stessa persona usa la stessa conversazione.
        sendToRecipient(tokenMemberA, coach.getId(), "Rebonjour")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.threadId").value(threadId));
    }

    @Test
    void member_cannot_message_other_member_and_no_thread_is_created() throws Exception {
        sendToRecipient(tokenMemberA, memberB.getId(), "Salut")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Vous ne pouvez pas contacter ce destinataire."));

        // Se l'invio è rifiutato non viene creata nessuna conversazione.
        mockMvc.perform(get("/thread").header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void member_cannot_message_non_canonical_admin() throws Exception {
        sendToRecipient(tokenMemberA, secondaryAdmin.getId(), "Bonjour")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Vous ne pouvez pas contacter ce destinataire."));
    }

    @Test
    void member_can_message_canonical_admin_masked_as_administration() throws Exception {
        int threadId = openThreadId(tokenMemberA, canonicalAdmin.getId());
        mockMvc.perform(get("/thread/" + threadId).header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interlocutor.role").value("ADMIN"))
                .andExpect(jsonPath("$.interlocutor.displayName").value("Club Canin (Administration)"));
    }

    @Test
    void first_message_with_blank_content_is_bad_request() throws Exception {
        mockMvc.perform(post("/messages")
                        .header("Authorization", "Bearer " + tokenMemberA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"recipientId":%d,"content":"   "}""".formatted(coach.getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void suspended_member_can_still_message_the_administration() throws Exception {
        // Un socio sospeso può comunque scrivere all'amministrazione (per esempio per contestare la sospensione).
        memberA.setMemberStatus(MemberStatus.SUSPENDED);
        memberDao.save(memberA);

        MvcResult first = sendToRecipient(tokenMemberA, canonicalAdmin.getId(),
                        "Bonjour, je conteste ma suspension.")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message.content").value("Bonjour, je conteste ma suspension."))
                .andReturn();
        int threadId = objectMapper.readTree(first.getResponse().getContentAsString())
                .get("threadId").asInt();

        sendMessage(tokenMemberA, threadId, "Merci de me repondre.")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("Merci de me repondre."));
    }

    // ---- un coach scrive solo ai suoi allievi, ma può rispondere a tutti ----

    @Test
    void coach_can_open_with_own_pupil_but_not_with_a_stranger() throws Exception {
        enrol(memberA, coach, ReservationStatus.CONFIRMED); // memberA è allievo del coach, memberB no

        sendToRecipient(tokenCoach, memberA.getId(), "Bonjour, rendez-vous demain.")
                .andExpect(status().isCreated());
        sendToRecipient(tokenCoach, memberB.getId(), "Bonjour")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Vous ne pouvez pas contacter ce destinataire."));
    }

    @Test
    void coach_replies_in_thread_opened_by_a_non_pupil() throws Exception {
        // memberB (non allievo) scrive al coach: il coach può rispondergli.
        int threadId = openThreadId(tokenMemberB, coach.getId());
        sendMessage(tokenCoach, threadId, "Bien sûr, venez à l'essai.")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mine").value(true));
    }

    // ---- rubrica del coach: solo i suoi allievi ----

    @Test
    void coach_contacts_restricted_to_own_course_members() throws Exception {
        enrol(memberA, coach, ReservationStatus.CONFIRMED);

        mockMvc.perform(get("/contacts").header("Authorization", "Bearer " + tokenCoach))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.role=='MEMBER')].displayName", hasItem("Jean Dupont")))
                .andExpect(jsonPath("$[?(@.displayName=='Paul Petit')]").isEmpty());
    }

    @Test
    void coach_contacts_exclude_cancelled_enrolment() throws Exception {
        // memberB ha solo una prenotazione CANCELLED: non è in rubrica.
        enrol(memberB, coach, ReservationStatus.CANCELLED);

        mockMvc.perform(get("/contacts").header("Authorization", "Bearer " + tokenCoach))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.displayName=='Paul Petit')]").isEmpty());
    }

    // ---- accesso alle conversazioni (anti-IDOR) ----

    @Test
    void other_users_thread_is_forbidden() throws Exception {
        int threadId = openThreadId(tokenMemberA, coach.getId());
        mockMvc.perform(get("/thread/" + threadId).header("Authorization", "Bearer " + tokenMemberB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Vous n'avez pas accès à cette conversation."));
    }

    @Test
    void nonexistent_thread_is_not_found() throws Exception {
        mockMvc.perform(get("/thread/999999").header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(status().isNotFound());
    }

    @Test
    void no_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/thread")).andExpect(status().isUnauthorized());
    }

    @Test
    void non_participant_cannot_post_message() throws Exception {
        int threadId = openThreadId(tokenMemberA, coach.getId());
        mockMvc.perform(post("/thread/" + threadId + "/message")
                        .header("Authorization", "Bearer " + tokenMemberB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"intrusion"}"""))
                .andExpect(status().isForbidden());
    }

    @Test
    void blank_message_is_bad_request() throws Exception {
        int threadId = openThreadId(tokenMemberA, coach.getId());
        mockMvc.perform(post("/thread/" + threadId + "/message")
                        .header("Authorization", "Bearer " + tokenMemberA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"   "}"""))
                .andExpect(status().isBadRequest());
    }

    // ---- hasNew ----

    @Test
    void hasNew_flow_reflects_reads_and_ownership() throws Exception {
        // openThreadId manda già un primo messaggio di memberA.
        int threadId = openThreadId(tokenMemberA, coach.getId());

        // Il coach risponde: per memberA c'è un messaggio nuovo.
        sendMessage(tokenCoach, threadId, "À 10h devant le club.").andExpect(status().isCreated());
        mockMvc.perform(get("/thread").header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].hasNew").value(true))
                .andExpect(jsonPath("$[0].lastMessageFromMe").value(false));

        // memberA apre la conversazione: hasNew torna false.
        mockMvc.perform(get("/thread/" + threadId).header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasNew").value(false))
                .andExpect(jsonPath("$.messages", hasSize(2)))
                .andExpect(jsonPath("$.messages[0].mine").value(true))
                .andExpect(jsonPath("$.messages[0].senderName").value("Jean Dupont"))
                .andExpect(jsonPath("$.messages[1].mine").value(false))
                .andExpect(jsonPath("$.messages[1].senderName").value("Sophie Martin"));
        mockMvc.perform(get("/thread").header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(jsonPath("$[0].hasNew").value(false));

        // memberA risponde: l'ultimo messaggio è suo, niente di nuovo per lui.
        sendMessage(tokenMemberA, threadId, "Merci !").andExpect(status().isCreated())
                .andExpect(jsonPath("$.mine").value(true));
        mockMvc.perform(get("/thread").header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(jsonPath("$[0].lastMessageFromMe").value(true))
                .andExpect(jsonPath("$[0].hasNew").value(false));
    }

    @Test
    void hasNew_and_order_survive_two_messages_at_the_very_same_instant() throws Exception {
        // Messaggi con lo stesso timestamp: prima il test qui sopra falliva a caso.
        // Qui forzo lo stesso istante per controllare che si usi l'id e non sentAt.
        int threadId = openThreadId(tokenMemberA, coach.getId());          // messaggio 1, di memberA
        sendMessage(tokenCoach, threadId, "À 10h devant le club.")         // messaggio 2, del coach
                .andExpect(status().isCreated());

        LocalDateTime sameInstant = LocalDateTime.of(2026, 8, 3, 10, 0);
        MessageThread thread = threadDao.findById(threadId).orElseThrow();
        messageDao.findByThreadOrderByIdAsc(thread).forEach(message -> {
            message.setSentAt(sameInstant);
            messageDao.save(message);
        });
        thread.setLastMessageAt(sameInstant);
        threadDao.save(thread);

        // Stesso istante della lettura, ma il messaggio del coach resta nuovo.
        mockMvc.perform(get("/thread").header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].hasNew").value(true))
                .andExpect(jsonPath("$[0].lastMessageFromMe").value(false));

        // I messaggi restano in ordine di invio. Questa GET segna come letto fino al messaggio 2.
        mockMvc.perform(get("/thread/" + threadId).header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages", hasSize(2)))
                .andExpect(jsonPath("$.messages[0].senderName").value("Jean Dupont"))
                .andExpect(jsonPath("$.messages[1].senderName").value("Sophie Martin"));

        // Un messaggio arrivato nello stesso istante della lettura deve risultare nuovo.
        sendMessage(tokenCoach, threadId, "Changement : 10h30.").andExpect(status().isCreated());
        MessageThread afterRead = threadDao.findById(threadId).orElseThrow();
        messageDao.findByThreadOrderByIdAsc(afterRead).forEach(message -> {
            message.setSentAt(sameInstant);
            messageDao.save(message);
        });
        afterRead.setLastMessageAt(sameInstant);
        threadDao.save(afterRead);

        mockMvc.perform(get("/thread").header("Authorization", "Bearer " + tokenMemberA))
                .andExpect(jsonPath("$[0].hasNew").value(true))
                .andExpect(jsonPath("$[0].lastMessageFromMe").value(false));
    }

/** POST /messages (primo messaggio). */
    private ResultActions sendToRecipient(String token, int recipientId, String content) throws Exception {
        return mockMvc.perform(post("/messages")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new NewBody(recipientId, content))));
    }

    private record NewBody(Integer recipientId, String content) {}

    /** Apre una conversazione con un primo messaggio e restituisce il threadId. */
    private int openThreadId(String token, int recipientId) throws Exception {
        MvcResult result = sendToRecipient(token, recipientId, "Bonjour").andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("threadId").asInt();
    }

    private ResultActions sendMessage(String token, int threadId, String content) throws Exception {
        return mockMvc.perform(post("/thread/" + threadId + "/message")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new SendBody(content))));
    }

    private record SendBody(String content) {}

    private String registerAndLogin(String firstName, String lastName, String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"%s","lastName":"%s","email":"%s","password":"password123","phoneNumber":"0612345678"}
                                """.formatted(firstName, lastName, email)))
                .andExpect(status().isCreated());
        return login(email);
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"password123"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private AppUser createAdmin(String firstName, String lastName, String email) {
        AppUser admin = new AppUser();
        admin.setFirstName(firstName);
        admin.setLastName(lastName);
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode("password123"));
        admin.setRegistrationDate(LocalDate.now());
        admin.setIsAdmin(true);
        return appUserDao.save(admin);
    }

    /** Iscrive un cane di member a un corso del coach, con lo stato dato. */
    private void enrol(Member member, Coach courseCoach, ReservationStatus status) {
        Breed breed = new Breed();
        breed.setName("Labrador");
        breed = breedDao.save(breed);

        CourseType type = new CourseType();
        type.setName("École du chiot");
        type.setDescription("Description du type de cours");
        type.setAgeMin(0);
        type.setAgeMax(null);
        type.setRequiredSkills(Set.of());
        type = courseTypeDao.save(type);

        Course course = new Course();
        course.setDate(LocalDate.now().plusDays(7));
        course.setStartTime(LocalTime.of(10, 0));
        course.setEndTime(LocalTime.of(11, 0));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(1);
        course.setMaxParticipants(5);
        course.setCoach(courseCoach);
        course.setCourseType(type);
        course = courseDao.save(course);

        Dog dog = new Dog();
        dog.setName("Rex");
        dog.setSex(Sex.MALE);
        dog.setDateOfBirth(LocalDate.now().minusMonths(6));
        dog.setBreed(breed);
        dog.setOwner(member);
        dog = dogDao.save(dog);

        Reservation reservation = new Reservation();
        reservation.setId(new Reservation.Key(course.getId(), dog.getId()));
        reservation.setCourse(course);
        reservation.setDog(dog);
        reservation.setReservationStatus(status);
        reservation.setMadeAt(LocalDateTime.now());
        reservationDao.save(reservation);
    }
}
