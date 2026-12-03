package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.BreedDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.dao.DogDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dao.SkillDao;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Breed;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.CoachStatus;
import org.mns.clubcaninbackend.model.CourseType;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.mns.clubcaninbackend.model.Sex;
import org.mns.clubcaninbackend.model.Skill;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Controlla che il backend accetti i body che il frontend manda davvero.
 * I body sono copiati in src/test/resources/fe-contracts (uno per servizio Angular).
 * È nato da due bug: un @NotNull su un campo che il frontend non manda dava 400,
 * e non lo vedeva nessuno perché i test Vitest mockano l'HTTP.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FrontendPayloadContractTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired RequestMappingHandlerMapping handlerMapping;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired MemberDao memberDao;
    @Autowired CoachDao coachDao;
    @Autowired BreedDao breedDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired DogDao dogDao;
    @Autowired SkillDao skillDao;

    private static final String PASSWORD = "password123";

    private String adminToken;    // admin
    private String memberToken;   // socio attivo
    private String coachToken;    // coach

    private Coach coach;
    private CourseType courseType;
    private Breed breed;
    private Dog seededDog;         // cane già seguito dal coach
    private Skill skill;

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

        Member member = new Member();
        member.setFirstName("Marie");
        member.setLastName("Curie");
        member.setEmail("member@club.fr");
        member.setPassword(passwordEncoder.encode(PASSWORD));
        member.setRegistrationDate(LocalDate.now());
        member.setIsAdmin(false);
        member.setMemberStatus(MemberStatus.ACTIVE);
        memberDao.save(member);
        memberToken = login("member@club.fr");

        coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach@club.fr");
        coach.setPassword(passwordEncoder.encode(PASSWORD));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coach.setStatus(CoachStatus.ACTIVE);
        coachDao.save(coach);
        coachToken = login("coach@club.fr");

        breed = new Breed();
        breed.setName("Labrador");
        breedDao.save(breed);

        courseType = new CourseType();
        courseType.setName("Adulte");
        courseType.setDescription("Cours pour chien adulte");
        courseType.setAgeMin(0);
        courseType.setAgeMax(null);
        courseTypeDao.save(courseType);

        skill = new Skill();
        skill.setName("Assis");
        skillDao.save(skill);

        // Cane del socio, solo per avere un id reale nel body di acquired-skill.
        // Il coach non l'ha seguito, quindi la risposta sarà 403: va bene così (vedi il test sotto).
        seededDog = new Dog();
        seededDog.setName("Medor");
        seededDog.setSex(Sex.MALE);
        seededDog.setDateOfBirth(LocalDate.of(2022, 1, 1));
        seededDog.setOwner(member);
        seededDog.setBreed(breed);
        dogDao.save(seededDog);
    }

    // POST /member senza memberStatus/isAdmin/registrationDate -> 201
    @Test
    void post_member_col_payload_reale_del_frontend_e_accettato() throws Exception {
        perform("/member", adminToken, "post-member.json", Map.of());
    }

    // POST /coach senza status/registrationDate -> 201
    @Test
    void post_coach_col_payload_reale_del_frontend_e_accettato() throws Exception {
        perform("/coach", adminToken, "post-coach.json", Map.of());
    }

    // POST /course senza minParticipants -> 201
    @Test
    void post_course_col_payload_reale_del_frontend_e_accettato() throws Exception {
        perform("/course", adminToken, "post-course.json",
                Map.of("courseTypeId", courseType.getId(), "coachId", coach.getId()));
    }

    // POST /dog senza owner (viene dal JWT) -> 201
    @Test
    void post_dog_col_payload_reale_del_frontend_e_accettato() throws Exception {
        perform("/dog", memberToken, "post-dog.json", Map.of("breedId", breed.getId()));
    }

    // POST /acquired-skill: qui non controllo 201, perché la risposta dipende da regole di dominio
    // (il coach deve aver seguito il cane). Mi basta che non sia 400 o 500:
    // la validazione dei campi viene prima del 403, quindi un campo mancante darebbe comunque 400.
    @Test
    void post_acquired_skill_col_payload_reale_del_frontend_non_e_rifiutato_come_malformato() throws Exception {
        int statusCode = mockMvc.perform(post("/acquired-skill")
                        .header("Authorization", "Bearer " + coachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(feBody("post-acquired-skill.json",
                                Map.of("dogId", seededDog.getId(), "skillId", skill.getId()))))
                .andReturn().getResponse().getStatus();
        assertThat(statusCode).isNotEqualTo(400).isNotEqualTo(500);
    }

    /**
     * Controlla che ogni chiamata del frontend (metodo + path, in fe-contracts/paths.txt)
     * esista nel backend. Nato da un bug: il frontend chiamava GET /skill che non esisteva (405)
     * e il menu delle competenze del coach restava vuoto.
     */
    @Test
    void i_path_chiamati_dal_frontend_sono_instradati() throws Exception {
        List<String> nonInstradati = new ArrayList<>();

        for (String line : feContractLines("paths.txt")) {
            String[] parts = line.split("\\s+", 2);
            String method = parts[0];
            String path = parts[1].trim();

            MockHttpServletRequest request = new MockHttpServletRequest(method, path);
            Object handler;
            try {
                handler = handlerMapping.getHandler(request);
            } catch (HttpRequestMethodNotSupportedException e) {
                // Il path esiste ma non con questo metodo (405).
                nonInstradati.add(method + " " + path + "  (405: il path esiste, ma non per " + method + ")");
                continue;
            }
            if (handler == null) {
                nonInstradati.add(method + " " + path + "  (404: nessun mapping per questo path)");
            }
        }

        assertThat(nonInstradati)
                .as("Path chiamati dai service Angular che il backend NON instrada. "
                        + "O il frontend chiama il path sbagliato, o il backend ha rimosso/rinominato la rotta, "
                        + "o fe-contracts/paths.txt non e' stato aggiornato dopo un cambio nei service (vedi la "
                        + "riga VINCOLANTE della fixture).")
                .isEmpty();
    }

    /** Righe di una fixture senza commenti (# in paths.txt, // nei JSON) e senza righe vuote. */
    private List<String> feContractLines(String fixture) throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/fe-contracts/" + fixture)) {
            if (in == null) {
                throw new IllegalStateException("Fixture di contratto FE assente: " + fixture);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#") && !line.startsWith("//"))
                    .map(line -> line.split("#")[0].strip())
                    .toList();
        }
    }

    /** Manda il body del frontend all'endpoint e si aspetta 201. */
    private void perform(String path, String token, String fixture, Map<String, Object> refs) throws Exception {
        mockMvc.perform(post(path)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(feBody(fixture, refs)))
                .andExpect(status().isCreated());
    }

    /** Carica la fixture, toglie i commenti // e sostituisce i segnaposto {{chiave}} con gli id veri. */
    private String feBody(String fixture, Map<String, Object> refs) throws Exception {
        String raw;
        try (InputStream in = getClass().getResourceAsStream("/fe-contracts/" + fixture)) {
            if (in == null) {
                throw new IllegalStateException("Fixture di contratto FE assente: " + fixture);
            }
            raw = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String json = raw.lines()
                .filter(line -> !line.stripLeading().startsWith("//"))
                .collect(Collectors.joining("\n"));
        for (Map.Entry<String, Object> ref : refs.entrySet()) {
            json = json.replace("{{" + ref.getKey() + "}}", String.valueOf(ref.getValue()));
        }
        // Se resta un segnaposto il JSON non è valido: meglio fallire qui con un messaggio chiaro.
        if (json.contains("{{")) {
            throw new IllegalStateException(
                    "Riferimento {{...}} non risolto nella fixture " + fixture + " (chiavi passate: "
                            + refs.keySet() + "): " + json);
        }
        return json;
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
