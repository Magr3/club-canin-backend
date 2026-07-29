package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'integrazione su {@code GET/PUT /member/me}: scoping dal JWT (mai da un id), lettura del
 * proprio profilo con {@code memberStatus} e senza {@code password}, 403 per un principal non-Member,
 * 401 senza token, e — cuore del ticket — anti-tamper: i campi fuori dal DTO
 * ({@code isAdmin, memberStatus, email, registrationDate}) non sono modificabili dal corpo.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MemberProfileControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired MemberDao memberDao;
    @Autowired CoachDao coachDao;

    private static final String PASSWORD = "password123";

    private String memberToken;
    private String coachToken;

    @BeforeEach
    void setUp() throws Exception {
        memberToken = registerAndLogin("membre@club.fr");

        // COACH: sottotipo Coach, isAdmin=false -> ROLE_COACH derivato (ADR-0002). Non ha profilo membre.
        Coach coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach@club.fr");
        coach.setPassword(passwordEncoder.encode(PASSWORD));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coachDao.save(coach);
        coachToken = login("coach@club.fr");
    }

    // ---- GET /member/me ----

    @Test
    void get_me_returns_own_profile_with_status_and_without_password() throws Exception {
        mockMvc.perform(get("/member/me").header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("membre@club.fr"))
                .andExpect(jsonPath("$.firstName").value("Marie"))
                .andExpect(jsonPath("$.memberStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void get_me_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/member/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void get_me_as_coach_is_forbidden() throws Exception {
        mockMvc.perform(get("/member/me").header("Authorization", "Bearer " + coachToken))
                .andExpect(status().isForbidden());
    }

    // ---- PUT /member/me ----

    @Test
    void put_me_updates_allowed_fields_and_persists() throws Exception {
        mockMvc.perform(put("/member/me")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jeanne","lastName":"Dubois","phoneNumber":"0699999999","photo":"jeanne.png"}
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/member/me").header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Jeanne"))
                .andExpect(jsonPath("$.lastName").value("Dubois"))
                .andExpect(jsonPath("$.phoneNumber").value("0699999999"))
                .andExpect(jsonPath("$.photo").value("jeanne.png"));
    }

    @Test
    void put_me_ignores_sensitive_fields_in_body() throws Exception {
        // Il corpo tenta di auto-promuoversi admin, auto-riattivarsi e cambiare email/registrazione.
        mockMvc.perform(put("/member/me")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jeanne","lastName":"Dubois",
                                 "isAdmin":true,"memberStatus":"BANNED","email":"hacker@evil.fr",
                                 "registrationDate":"2000-01-01","id":9999}
                                """))
                .andExpect(status().isNoContent());

        // Verifica in DB: i campi sensibili restano invariati.
        Member persisted = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        assertThat(persisted.getFirstName()).isEqualTo("Jeanne");   // il campo lecito e cambiato
        assertThat(persisted.getIsAdmin()).isFalse();                // NON auto-promosso
        assertThat(persisted.getMemberStatus().name()).isEqualTo("ACTIVE");  // NON auto-riattivato
        assertThat(persisted.getEmail()).isEqualTo("membre@club.fr");        // email invariata
        assertThat(persisted.getRegistrationDate()).isEqualTo(LocalDate.now());  // registrazione invariata

        // email hacker@evil.fr non e mai stata registrata.
        assertThat(appUserDao.findByEmail("hacker@evil.fr")).isEmpty();
    }

    @Test
    void put_me_preserves_password() throws Exception {
        // Il profilo self-service non tocca la password (fuori dal DTO): dopo un update la password
        // esistente resta valida (non azzerata). Il cambio-password vive in un endpoint dedicato.
        mockMvc.perform(put("/member/me")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jeanne","lastName":"Dubois"}
                                """))
                .andExpect(status().isNoContent());

        // La password originale continua ad autenticare (login -> 200).
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"membre@club.fr","password":"%s"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void put_me_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(put("/member/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jeanne","lastName":"Dubois"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void put_me_as_coach_is_forbidden() throws Exception {
        mockMvc.perform(put("/member/me")
                        .header("Authorization", "Bearer " + coachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jeanne","lastName":"Dubois"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void put_me_as_suspended_is_forbidden() throws Exception {
        // Un membre suspendu ne modifie pas son profil (ticket 12): gate @IsActiveMember -> 403.
        // La verifica vive qui: il test omologo del 13a era @Disabled in attesa di questo ticket.
        Member member = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        member.setMemberStatus(MemberStatus.SUSPENDED);
        memberDao.save(member);

        mockMvc.perform(put("/member/me")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jeanne","lastName":"Dubois"}
                                """))
                .andExpect(status().isForbidden());
    }

    // ---- POST /member/me/password ----

    @Test
    void change_password_with_correct_current_rehashes_and_rotates_login() throws Exception {
        String newPassword = "nouveauMotDePasse1";

        mockMvc.perform(post("/member/me/password")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"%s"}
                                """.formatted(PASSWORD, newPassword)))
                .andExpect(status().isNoContent());

        // In DB la password e hashata (mai in chiaro) e combacia con la nuova.
        Member persisted = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        assertThat(persisted.getPassword()).isNotEqualTo(newPassword);
        assertThat(passwordEncoder.matches(newPassword, persisted.getPassword())).isTrue();

        // La nuova password autentica (200), la vecchia no (401).
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"membre@club.fr","password":"%s"}
                                """.formatted(newPassword)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"membre@club.fr","password":"%s"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void change_password_with_wrong_current_is_forbidden_and_leaves_password_unchanged() throws Exception {
        Member before = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        String hashBefore = before.getPassword();

        mockMvc.perform(post("/member/me/password")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"mauvaisMotDePasse","newPassword":"nouveauMotDePasse1"}
                                """))
                .andExpect(status().isForbidden());

        // La password in DB e invariata: nessun cambio senza la corrente esatta.
        Member after = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        assertThat(after.getPassword()).isEqualTo(hashBefore);
    }

    @Test
    void change_password_rejects_short_new_password() throws Exception {
        mockMvc.perform(post("/member/me/password")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"court"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void change_password_rejects_blank_current_password() throws Exception {
        mockMvc.perform(post("/member/me/password")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"","newPassword":"nouveauMotDePasse1"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void change_password_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(post("/member/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"nouveauMotDePasse1"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void change_password_as_coach_is_forbidden() throws Exception {
        // Un account non-Member non ha profilo membre: 403 da currentMember (non dal gate, qui assente).
        mockMvc.perform(post("/member/me/password")
                        .header("Authorization", "Bearer " + coachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"nouveauMotDePasse1"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isForbidden());
    }

    @Test
    void change_password_as_suspended_is_allowed() throws Exception {
        // La password e credenziale dell'utente, non risorsa del club: la regola di 12 («un sospeso
        // non scrive risorse del club») non la copre. Anzi, la sospensione puo essere conseguenza di
        // un account compromesso -> il cambio password e il rimedio, non va bloccato. NIENTE gate qui.
        Member member = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        member.setMemberStatus(MemberStatus.SUSPENDED);
        memberDao.save(member);

        String newPassword = "nouveauMotDePasse1";
        mockMvc.perform(post("/member/me/password")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"%s"}
                                """.formatted(PASSWORD, newPassword)))
                .andExpect(status().isNoContent());

        // Il cambio prende effetto anche da sospeso: la nuova password e hashata in DB.
        Member persisted = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        assertThat(passwordEncoder.matches(newPassword, persisted.getPassword())).isTrue();
    }

    @Test
    void member_only_paths_stay_admin_only() throws Exception {
        // Il nuovo controller mappa /member/me senza @IsAdmin: verifichiamo che NON abbia aperto
        // i path admin di MemberController (/member/list resta 403 per un Member normale).
        mockMvc.perform(get("/member/list").header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void put_me_rejects_invalid_body() throws Exception {
        // firstName troppo corto (< 2) -> 400 di validazione.
        mockMvc.perform(put("/member/me")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"J","lastName":"Dubois"}
                                """))
                .andExpect(status().isBadRequest());
    }

    // ---- helper ----

    private String registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","email":"%s","password":"%s","phoneNumber":"0612345678"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated());
        return login(email, PASSWORD);
    }

    private String login(String email) throws Exception {
        return login(email, PASSWORD);
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
