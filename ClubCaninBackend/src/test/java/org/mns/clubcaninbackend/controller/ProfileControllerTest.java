package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.model.AppUser;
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
 * Test d'integrazione su {@code GET/PUT /profile/me} e {@code POST /profile/me/password}: il profilo
 * self-service <b>role-agnostic</b>. Cuore del ticket: la mina disinnescata — un Coach (che ha
 * {@code isActiveMember == false} per costruzione) legge e scrive il proprio profilo senza 403 — e il
 * {@code role} derivato dal tipo ({@code USER/COACH/ADMIN}, senza prefisso {@code ROLE_}), contratto
 * stabile per il frontend. Il gate {@code @CanWriteOwnProfile} vale solo per il membre sospeso.
 * <p>
 * {@code MemberProfileControllerTest} resta il guardiano della non-regressione di {@code /member/me}:
 * qui si verifica solo che i coach continuino a essere respinti da quel path (403).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProfileControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired MemberDao memberDao;
    @Autowired CoachDao coachDao;

    private static final String PASSWORD = "password123";

    private String memberToken;
    private String coachToken;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        // MEMBER: creato via register (Member ACTIVE, isAdmin=false -> ROLE_USER derivato).
        memberToken = registerAndLogin("membre@club.fr");

        // COACH: sottotipo Coach, isAdmin=false -> ROLE_COACH derivato (ADR-0002).
        Coach coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach@club.fr");
        coach.setPassword(passwordEncoder.encode(PASSWORD));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coachDao.save(coach);
        coachToken = login("coach@club.fr");

        // ADMIN: AppUser nudo con isAdmin=true -> ROLE_ADMIN derivato (indipendente dal sottotipo).
        AppUser admin = new AppUser();
        admin.setFirstName("Alice");
        admin.setLastName("Responsable");
        admin.setEmail("admin@club.fr");
        admin.setPassword(passwordEncoder.encode(PASSWORD));
        admin.setRegistrationDate(LocalDate.now());
        admin.setIsAdmin(true);
        appUserDao.save(admin);
        adminToken = login("admin@club.fr");
    }

    // ---- GET /profile/me : 200 + role esatto, per ogni ruolo ----

    @Test
    void get_profile_as_member_returns_role_user() throws Exception {
        mockMvc.perform(get("/profile/me").header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("membre@club.fr"))
                .andExpect(jsonPath("$.firstName").value("Marie"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.isAdmin").value(false))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void get_profile_as_coach_returns_role_coach() throws Exception {
        mockMvc.perform(get("/profile/me").header("Authorization", "Bearer " + coachToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("coach@club.fr"))
                .andExpect(jsonPath("$.firstName").value("Sophie"))
                .andExpect(jsonPath("$.role").value("COACH"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void get_profile_as_admin_returns_role_admin() throws Exception {
        mockMvc.perform(get("/profile/me").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@club.fr"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.isAdmin").value(true))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void get_profile_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/profile/me"))
                .andExpect(status().isUnauthorized());
    }

    // ---- PUT /profile/me : la mina disinnescata (coach 204), gate sul sospeso ----

    @Test
    void put_profile_as_coach_updates_and_persists() throws Exception {
        // La mina: un Coach ha isActiveMember() == false. @CanWriteOwnProfile passa lo stesso -> 204.
        mockMvc.perform(put("/profile/me")
                        .header("Authorization", "Bearer " + coachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Sophia","lastName":"Martinet","phoneNumber":"0611112222","photo":"sophia.png"}
                                """))
                .andExpect(status().isNoContent());

        Coach persisted = (Coach) appUserDao.findByEmail("coach@club.fr").orElseThrow();
        assertThat(persisted.getFirstName()).isEqualTo("Sophia");
        assertThat(persisted.getLastName()).isEqualTo("Martinet");
        assertThat(persisted.getPhoneNumber()).isEqualTo("0611112222");
        assertThat(persisted.getPhoto()).isEqualTo("sophia.png");
    }

    @Test
    void put_profile_as_admin_updates() throws Exception {
        mockMvc.perform(put("/profile/me")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Alicia","lastName":"Chef"}
                                """))
                .andExpect(status().isNoContent());
    }

    @Test
    void put_profile_as_active_member_updates() throws Exception {
        mockMvc.perform(put("/profile/me")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jeanne","lastName":"Dubois"}
                                """))
                .andExpect(status().isNoContent());

        Member persisted = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        assertThat(persisted.getFirstName()).isEqualTo("Jeanne");
    }

    @Test
    void put_profile_as_suspended_member_is_forbidden() throws Exception {
        // Il gate @CanWriteOwnProfile vale per il Membre: SUSPENDED -> isProfileWritable() false -> 403.
        Member member = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        member.setMemberStatus(MemberStatus.SUSPENDED);
        memberDao.save(member);

        mockMvc.perform(put("/profile/me")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jeanne","lastName":"Dubois"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_profile_as_suspended_member_still_reads() throws Exception {
        // La lettura non e gateata: un sospeso legge sempre il proprio profilo (200).
        Member member = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        member.setMemberStatus(MemberStatus.SUSPENDED);
        memberDao.save(member);

        mockMvc.perform(get("/profile/me").header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void put_profile_ignores_sensitive_fields_in_body() throws Exception {
        // Anti-tamper: i campi fuori dal DTO (isAdmin, email, id, registrationDate) restano invariati.
        mockMvc.perform(put("/profile/me")
                        .header("Authorization", "Bearer " + coachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Sophia","lastName":"Martin",
                                 "isAdmin":true,"email":"hacker@evil.fr","id":9999,
                                 "registrationDate":"2000-01-01"}
                                """))
                .andExpect(status().isNoContent());

        Coach persisted = (Coach) appUserDao.findByEmail("coach@club.fr").orElseThrow();
        assertThat(persisted.getIsAdmin()).isFalse();
        assertThat(persisted.getEmail()).isEqualTo("coach@club.fr");
        assertThat(persisted.getRegistrationDate()).isEqualTo(LocalDate.now());
        assertThat(appUserDao.findByEmail("hacker@evil.fr")).isEmpty();
    }

    @Test
    void put_profile_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(put("/profile/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Jeanne","lastName":"Dubois"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void put_profile_rejects_invalid_body() throws Exception {
        mockMvc.perform(put("/profile/me")
                        .header("Authorization", "Bearer " + coachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"S","lastName":"Martin"}
                                """))
                .andExpect(status().isBadRequest());
    }

    // ---- /member/me resta membre-only: il coach e ancora respinto (non-regressione) ----

    @Test
    void get_member_me_as_coach_is_still_forbidden() throws Exception {
        mockMvc.perform(get("/member/me").header("Authorization", "Bearer " + coachToken))
                .andExpect(status().isForbidden());
    }

    // ---- POST /profile/me/password : generalizzato, nessun gate di stato ----

    @Test
    void change_password_as_coach_with_correct_current_rotates_login() throws Exception {
        // Il coach non puo usare /member/me/password (403); /profile/me/password glielo consente.
        String newPassword = "nouveauMotDePasse1";

        mockMvc.perform(post("/profile/me/password")
                        .header("Authorization", "Bearer " + coachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"%s"}
                                """.formatted(PASSWORD, newPassword)))
                .andExpect(status().isNoContent());

        Coach persisted = (Coach) appUserDao.findByEmail("coach@club.fr").orElseThrow();
        assertThat(passwordEncoder.matches(newPassword, persisted.getPassword())).isTrue();

        // La nuova password autentica (200), la vecchia no (401).
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"coach@club.fr","password":"%s"}
                                """.formatted(newPassword)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"coach@club.fr","password":"%s"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void change_password_with_wrong_current_is_forbidden() throws Exception {
        Coach before = (Coach) appUserDao.findByEmail("coach@club.fr").orElseThrow();
        String hashBefore = before.getPassword();

        mockMvc.perform(post("/profile/me/password")
                        .header("Authorization", "Bearer " + coachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"mauvaisMotDePasse","newPassword":"nouveauMotDePasse1"}
                                """))
                .andExpect(status().isForbidden());

        Coach after = (Coach) appUserDao.findByEmail("coach@club.fr").orElseThrow();
        assertThat(after.getPassword()).isEqualTo(hashBefore);
    }

    @Test
    void change_password_as_suspended_member_is_allowed() throws Exception {
        // Nessun gate di stato: la password e credenziale dell'utente (dottrina «risorse del club»).
        Member member = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        member.setMemberStatus(MemberStatus.SUSPENDED);
        memberDao.save(member);

        String newPassword = "nouveauMotDePasse1";
        mockMvc.perform(post("/profile/me/password")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"%s"}
                                """.formatted(PASSWORD, newPassword)))
                .andExpect(status().isNoContent());

        Member persisted = (Member) appUserDao.findByEmail("membre@club.fr").orElseThrow();
        assertThat(passwordEncoder.matches(newPassword, persisted.getPassword())).isTrue();
    }

    @Test
    void change_password_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(post("/profile/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"%s","newPassword":"nouveauMotDePasse1"}
                                """.formatted(PASSWORD)))
                .andExpect(status().isUnauthorized());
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
