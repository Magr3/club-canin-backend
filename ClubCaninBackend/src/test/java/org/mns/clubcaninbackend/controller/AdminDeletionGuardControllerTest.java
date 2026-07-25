package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.model.AppUser;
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

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guard "last admin" su {@code DELETE /user/{id}} (chiamante gia' ADMIN via @IsAdmin). Due invarianti:
 * l'admin canonico (contatto messaggistica) e' inamovibile, e non si scende mai sotto un admin. In
 * entrambi i casi 409 con messaggio distinto; ripristino solo via runbook DB, mai backdoor applicativa.
 * Profilo test (H2, seed off): la canonical-admin-email resta il default {@code admin@club.fr}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminDeletionGuardControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;

    private static final String PASSWORD = "password123";
    private static final String CANONICAL_EMAIL = "admin@club.fr";

    @Test
    void deleting_the_canonical_admin_is_rejected_with_409() throws Exception {
        // Canonico + un secondo admin: cosi' non e' anche l'ultimo -> deve scattare il guard canonico.
        int canonicalId = createAdmin(CANONICAL_EMAIL);
        createAdmin("admin2@club.fr");
        String adminToken = login(CANONICAL_EMAIL);

        mockMvc.perform(delete("/user/" + canonicalId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("administrateur canonique")));
    }

    @Test
    void deleting_the_last_admin_is_rejected_with_409() throws Exception {
        // Unico admin, non canonico: il guard canonico non si applica -> deve scattare il guard last-admin.
        int lastAdminId = createAdmin("boss@club.fr");
        String adminToken = login("boss@club.fr");

        mockMvc.perform(delete("/user/" + lastAdminId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("dernier administrateur")));
    }

    @Test
    void deleting_a_non_canonical_admin_with_others_present_is_allowed() throws Exception {
        // Due admin, ne cancello uno non canonico: entrambi i guard passano -> 204.
        createAdmin(CANONICAL_EMAIL);
        int adjointId = createAdmin("adjoint@club.fr");
        String adminToken = login(CANONICAL_EMAIL);

        mockMvc.perform(delete("/user/" + adjointId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleting_a_normal_user_is_allowed() throws Exception {
        createAdmin(CANONICAL_EMAIL);
        int userId = createNonAdmin("membre@club.fr");
        String adminToken = login(CANONICAL_EMAIL);

        mockMvc.perform(delete("/user/" + userId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    // ---- helper ----

    private int createAdmin(String email) {
        return saveUser(email, true);
    }

    private int createNonAdmin(String email) {
        return saveUser(email, false);
    }

    private int saveUser(String email, boolean isAdmin) {
        AppUser user = new AppUser();
        user.setFirstName("Alice");
        user.setLastName("Responsable");
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(PASSWORD));
        user.setRegistrationDate(LocalDate.now());
        user.setIsAdmin(isAdmin);
        return appUserDao.save(user).getId();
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
