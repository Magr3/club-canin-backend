package org.mns.clubcaninbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Ticket 11 — BANNED interdetto all'autenticazione. Verifica il gate isEnabled():
 * login rifiutato per un BANNED, effetto immediato anche su un token gia emesso (il filtro
 * ricarica l'utente dal DB a ogni richiesta), SUSPENDED/ACTIVE restano autenticabili.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BannedAccountAuthenticationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    AppUserDao appUserDao;

    private void register(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","email":"%s","password":"password123","phoneNumber":"0612345678"}
                                """.formatted(email)))
                .andExpect(status().isCreated());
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

    private void setStatus(String email, MemberStatus status) {
        Member member = (Member) appUserDao.findByEmail(email).orElseThrow();
        member.setMemberStatus(status);
        appUserDao.saveAndFlush(member);
    }

    @Test
    void active_member_can_login() throws Exception {
        register("active@test.fr");
        login("active@test.fr"); // 200 asserito nell'helper
    }

    @Test
    void suspended_member_can_still_authenticate() throws Exception {
        register("suspended@test.fr");
        setStatus("suspended@test.fr", MemberStatus.SUSPENDED);

        String token = login("suspended@test.fr"); // login 200: sospeso, non disabilitato
        mockMvc.perform(get("/reservation").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()); // lettura autenticata intatta
    }

    @Test
    void banned_member_cannot_login() throws Exception {
        register("banned@test.fr");
        setStatus("banned@test.fr", MemberStatus.BANNED);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"banned@test.fr","password":"password123"}
                                """))
                .andExpect(status().isUnauthorized()); // DisabledException -> 401
    }

    @Test
    void ban_after_token_issued_is_rejected_on_next_request() throws Exception {
        register("later-banned@test.fr");
        String token = login("later-banned@test.fr"); // token emesso da ACTIVE

        setStatus("later-banned@test.fr", MemberStatus.BANNED); // bandito dopo

        // il filtro ricarica dal DB -> isEnabled() false -> 401 anche col token valido
        mockMvc.perform(get("/reservation").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }
}
