package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.CoachStatus;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Regressione del 41a chiusa dal 41b. Il 41a ha tolto {@code @NotNull(OnCreate)} dal campo condiviso
 * {@code AppUser.registrationDate} e l'ha forzata a {@code now()} <b>solo in {@code MemberController}</b> :
 * {@code createCoach}/{@code createUser} non la forzavano e {@code AppUser} non ha default di campo, quindi
 * un body senza data finiva in <b>500</b> (violazione {@code NOT NULL} in DB), non piu' 400. Il fix la
 * garantisce in un punto solo — un {@code @PrePersist} su {@code AppUser} — che copre ogni sotto-tipo.
 *
 * <p>Questi test inviano <b>esattamente il payload minimo</b> ({@code firstName,lastName,email,password}),
 * senza {@code registrationDate} : e' il body che un creatore di coach/user (37e a venire) invierebbe. La
 * bean-validation e' eseguita da MockMvc, quindi il percorso e' reale (validate → insert → @PrePersist).
 * Dati creati via DAO nel profilo test (H2) ; token admin emesso via login, come negli altri test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RegistrationDatePrePersistControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired CoachDao coachDao;

    private static final String PASSWORD = "password123";

    private String adminToken;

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
    }

    // A — POST /coach senza registrationDate : 201 (non 500), data forzata a oggi dal @PrePersist.
    @Test
    void post_coach_without_registration_date_is_created_and_date_defaults_to_today() throws Exception {
        MvcResult result = mockMvc.perform(post("/coach")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Paul","lastName":"Durand","email":"paul@club.fr",
                                 "password":"password123"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        int id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
        assertThat(coachDao.findById(id).orElseThrow().getRegistrationDate()).isEqualTo(LocalDate.now());
        // Coerenza col resto del ticket : lo stato nasce comunque ACTIVE.
        assertThat(coachDao.findById(id).orElseThrow().getStatus()).isEqualTo(CoachStatus.ACTIVE);
    }

    // B — POST /user senza registrationDate : 201 (non 500), data forzata a oggi dal @PrePersist.
    @Test
    void post_user_without_registration_date_is_created_and_date_defaults_to_today() throws Exception {
        MvcResult result = mockMvc.perform(post("/user")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Chloé","lastName":"Petit","email":"chloe@club.fr",
                                 "password":"password123"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        int id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
        assertThat(appUserDao.findById(id).orElseThrow().getRegistrationDate()).isEqualTo(LocalDate.now());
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
