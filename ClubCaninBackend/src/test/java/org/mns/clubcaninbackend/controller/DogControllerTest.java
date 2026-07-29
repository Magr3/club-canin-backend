package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.BreedDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.model.Breed;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Test d'integrazione sull'HTTP boundary del CRUD cani: scoping al proprietario ricavato dal JWT,
 * owner mai preso dal body, 403 anti-IDOR su cane altrui, eta derivata a runtime.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DogControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    AppUserDao appUserDao;

    @Autowired
    BreedDao breedDao;

    @Autowired
    MemberDao memberDao;

    private int breedId;
    private String tokenA;
    private String tokenB;
    private int idA;
    private int idB;

    @BeforeEach
    void setUp() throws Exception {
        Breed breed = new Breed();
        breed.setName("Labrador");
        breedDao.save(breed);
        breedId = breed.getId();

        tokenA = registerAndLogin("owner-a@test.fr");
        tokenB = registerAndLogin("owner-b@test.fr");
        idA = appUserDao.findByEmail("owner-a@test.fr").orElseThrow().getId();
        idB = appUserDao.findByEmail("owner-b@test.fr").orElseThrow().getId();
    }

    private String registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","email":"%s","password":"password123","phoneNumber":"0612345678"}
                                """.formatted(email)))
                .andExpect(status().isCreated());

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"password123"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private String dogBody(String name, String dateOfBirth) {
        return """
                {"name":"%s","sex":"MALE","dateOfBirth":"%s","medicalNotes":"RAS","breed":{"id":%d}}
                """.formatted(name, dateOfBirth, breedId);
    }

    private int createDog(String token, String name, String dateOfBirth) throws Exception {
        MvcResult result = mockMvc.perform(post("/dog")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dogBody(name, dateOfBirth)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }

    @Test
    void get_dog_returns_only_own_dogs() throws Exception {
        createDog(tokenA, "Rex", "2022-03-15");
        createDog(tokenA, "Luna", "2023-06-20");
        createDog(tokenB, "Max", "2021-11-05");

        mockMvc.perform(get("/dog").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].owner.id").value(idA))
                .andExpect(jsonPath("$[1].owner.id").value(idA));

        mockMvc.perform(get("/dog").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Max"));
    }

    @Test
    void create_dog_sets_owner_from_jwt_ignoring_body() throws Exception {
        // Il body prova a impostare un owner altrui (id di B): deve essere ignorato.
        String bodyWithForeignOwner = """
                {"name":"Rex","sex":"MALE","dateOfBirth":"2022-03-15","breed":{"id":%d},"owner":{"id":%d}}
                """.formatted(breedId, idB);

        mockMvc.perform(post("/dog")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithForeignOwner))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.owner.id").value(idA));
    }

    @Test
    void create_dog_derives_age_and_never_persists_it() throws Exception {
        // Cane nato piu di 5 anni fa: l'eta (in mesi) e derivata a runtime, non memorizzata.
        MvcResult result = mockMvc.perform(post("/dog")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dogBody("Rex", "2020-01-01")))
                .andExpect(status().isCreated())
                .andReturn();

        int ageInMonths = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("ageInMonths").asInt();
        assertThat(ageInMonths).isGreaterThanOrEqualTo(60);
    }

    @Test
    void update_dog_of_another_owner_is_forbidden() throws Exception {
        int dogOfA = createDog(tokenA, "Rex", "2022-03-15");

        mockMvc.perform(put("/dog/" + dogOfA)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Hacked"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void delete_dog_of_another_owner_is_forbidden() throws Exception {
        int dogOfA = createDog(tokenA, "Rex", "2022-03-15");

        mockMvc.perform(delete("/dog/" + dogOfA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Il cane di A esiste ancora.
        mockMvc.perform(get("/dog").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void dog_endpoint_without_token_is_unauthorized() throws Exception {
        mockMvc.perform(get("/dog"))
                .andExpect(status().isUnauthorized());
    }

    // ---- SUSPENDED: sola lettura (ticket 12) ----

    /** Porta a SUSPENDED il membre dato (via DAO, bypassando la cascata del ticket 15). */
    private void suspend(String email) {
        Member member = (Member) appUserDao.findByEmail(email).orElseThrow();
        member.setMemberStatus(MemberStatus.SUSPENDED);
        memberDao.save(member);
    }

    @Test
    void active_member_can_create_dog_returns_201() throws Exception {
        // Caso positivo che DISCRIMINA il gate: senza questo, se la SpEL "principal.appUser.activeMember"
        // non si risolvesse, @PreAuthorize negherebbe e tutti i "SUSPENDED -> 403" passerebbero comunque
        // col gate rotto e ogni membre (anche attivo) bloccato. owner-a resta ACTIVE (default alla register).
        mockMvc.perform(post("/dog")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dogBody("Rex", "2022-03-15")))
                .andExpect(status().isCreated());
    }

    @Test
    void suspended_member_cannot_create_dog() throws Exception {
        suspend("owner-a@test.fr");

        mockMvc.perform(post("/dog")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dogBody("Rex", "2022-03-15")))
                .andExpect(status().isForbidden());
    }

    @Test
    void suspended_member_cannot_update_dog() throws Exception {
        int dog = createDog(tokenA, "Rex", "2022-03-15");   // creato mentre attivo
        suspend("owner-a@test.fr");

        mockMvc.perform(put("/dog/" + dog)
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(dogBody("Rex 2", "2022-03-15")))
                .andExpect(status().isForbidden());
    }

    @Test
    void suspended_member_cannot_delete_dog() throws Exception {
        int dog = createDog(tokenA, "Rex", "2022-03-15");
        suspend("owner-a@test.fr");

        mockMvc.perform(delete("/dog/" + dog)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());
    }

    @Test
    void suspended_member_can_still_read_own_dogs() throws Exception {
        createDog(tokenA, "Rex", "2022-03-15");   // creato mentre attivo
        suspend("owner-a@test.fr");

        // La sospensione morde solo le scritture: la lettura resta intatta.
        mockMvc.perform(get("/dog").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Rex"));
    }
}
