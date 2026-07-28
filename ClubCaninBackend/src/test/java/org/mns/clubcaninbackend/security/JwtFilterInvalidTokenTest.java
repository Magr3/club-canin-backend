package org.mns.clubcaninbackend.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Regressione sul JwtFilter: un token invalido (header malformato, firma errata, scaduto) deve dare
 * 401 e MAI 500 sul percorso HTTP reale. Guardia che il gate isEnabled() nel filtro non trasformi un
 * token invalido in un 500. Endpoint protetto: GET /reservation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JwtFilterInvalidTokenTest {

    // stesso secret del profilo test (application-test.properties)
    private static final String SECRET = "test-secret-0123456789-0123456789-0123456789-abcdef";
    // secret DIVERSO, per firmare un token con chiave sbagliata (>= 256 bit)
    private static final String OTHER = "altro-secret-9876543210-9876543210-9876543210-fedcba";

    @Autowired
    MockMvc mockMvc;

    @Test
    void header_malformato_senza_bearer() throws Exception {
        mockMvc.perform(get("/reservation").header("Authorization", "Basic abc"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void header_bearer_vuoto() throws Exception {
        mockMvc.perform(get("/reservation").header("Authorization", "Bearer "))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void token_malformato() throws Exception {
        mockMvc.perform(get("/reservation").header("Authorization", "Bearer non-e-un-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void firma_non_valida() throws Exception {
        SecretKey wrongKey = Keys.hmacShaKeyFor(OTHER.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder().subject("x@test.fr")
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(wrongKey).compact();
        mockMvc.perform(get("/reservation").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void token_scaduto() throws Exception {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder().subject("x@test.fr")
                .issuedAt(new Date(System.currentTimeMillis() - 120000))
                .expiration(new Date(System.currentTimeMillis() - 60000))
                .signWith(key).compact();
        mockMvc.perform(get("/reservation").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }
}
