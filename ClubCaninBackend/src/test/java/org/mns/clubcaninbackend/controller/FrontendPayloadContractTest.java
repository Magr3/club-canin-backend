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
 * Guardia di contratto FE&harr;BE (ticket 42, Fase 1). Chiude la classe — non un'istanza — dietro i bug
 * 38 (<code>minParticipants</code>) e 41 (<code>memberStatus</code>): un <code>@NotNull(OnCreate/OnUpdate)</code>
 * su un campo <b>server-owned</b> che il frontend non invia rifiuta il payload reale del FE. Sfuggiva perche'
 * i Vitest del FE mockano l'HTTP (non attraversano mai la bean-validation del controller) e i test BE che
 * toccano l'endpoint mandano un payload <i>completo</i>, non quello <i>reale</i> del FE.
 *
 * <p><b>Cosa fa:</b> per ogni scrittura consumata dal FE invia <b>esattamente il payload minimo che il
 * service Angular costruisce</b> (fixture in <code>src/test/resources/fe-contracts/</code>, una per
 * (service, metodo), ciascuna con l'header <code>SOURCE</code> che dichiara il file <code>.ts</code> + tipo)
 * e asserisce che il body <b>e' accettato</b>. La fixture NON e' un clone del payload di cui si asserisce
 * l'uguaglianza: e' il body reale, di cui si verifica il solo invariante «il FE e' accettato». Aggiungere un
 * campo opzionale nel service non rompe il test; togliere un campo obbligatorio (o rimettere un
 * <code>@NotNull</code> su un campo server-owned) si.
 *
 * <p><b>Perche' MockMvc (non il container del 40):</b> la bean-validation <code>@NotNull</code> <b>e'</b>
 * eseguita da MockMvc (l'eccezione e' risolta nel DispatcherServlet). Il 40 richiese il container solo per un
 * bug dell'ERROR-dispatch del servlet; questa classe (campo mancante &rarr; rifiuto) e' colta da MockMvc, piu'
 * economico.
 *
 * <p><b>Perche' si asserisce 201 e non un bare «non 400»:</b> la classe si e' manifestata sia come <b>400</b>
 * (38/41, campo <code>@NotNull</code> mancante) sia come <b>500</b> (censimento 42: <code>registrationDate</code>
 * non forzata in <code>createCoach</code>, chiusa dal 41b via <code>@PrePersist</code>). «Non 400» mancherebbe
 * la variante 500. Asserire il successo documentato (201) e' strettamente piu' forte e non introduce deriva
 * (non si asserisce l'uguaglianza del payload). <b>Eccezione</b>: <code>POST /acquired-skill</code>, la cui
 * accettazione dipende da regole di dominio (coach titolare, partecipazione) estranee alla classe
 * <code>@NotNull</code>; li' si asserisce l'invariante isolato «ne' 400 ne' 500» (un 403 di dominio e'
 * ammesso), per non far guardare alla rete cio' che non le compete. Dati seed via DAO nel profilo test
 * (H2); token via login.
 *
 * <p><b>Perimetro (censimento 42):</b> sugli endpoint FE attuali il censimento ha trovato 0 buchi residui —
 * il valore e' <b>preventivo</b>. member/course/dog/acquired-skill sono qui come <b>non-regressione</b>;
 * <b>coach</b> e' incluso in anticipo perche' il 37e (creazione coach) lo consumera' e ha gia' incontrato il
 * buco <code>registrationDate</code>: la rete deve stare in piedi <b>prima</b> del 37e.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FrontendPayloadContractTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    /** Il routing di Spring, interrogato direttamente dalla guardia sui path (48): niente auth, niente DB. */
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

    private String adminToken;    // POST /member, /coach, /course (@IsAdmin)
    private String memberToken;   // POST /dog (@IsActiveMember, owner dal JWT)
    private String coachToken;    // POST /acquired-skill (coach titolare, coach dal token)

    private Coach coach;
    private CourseType courseType;
    private Breed breed;
    private Dog seededDog;         // cane gia' istruito dal coach (reservation CONFIRMED) -> validabile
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

        // Cane del membre, per dare un id reale al riferimento {{dogId}} della fixture acquired-skill.
        // Deliberatamente SENZA seance/reservation col coach: cosi' il coach non e' titolare del cane e la
        // regola di dominio risponde 403 -- il che ci basta (vedi post_acquired_skill_...).
        seededDog = new Dog();
        seededDog.setName("Medor");
        seededDog.setSex(Sex.MALE);
        seededDog.setDateOfBirth(LocalDate.of(2022, 1, 1));
        seededDog.setOwner(member);
        seededDog.setBreed(breed);
        dogDao.save(seededDog);
    }

    // POST /member -- CreateMemberPayload (senza memberStatus/isAdmin/registrationDate) -> 201 (classe del 41).
    @Test
    void post_member_col_payload_reale_del_frontend_e_accettato() throws Exception {
        perform("/member", adminToken, "post-member.json", Map.of());
    }

    // POST /coach -- payload del 37e (senza status/registrationDate) -> 201 (buco registrationDate chiuso dal 41b).
    @Test
    void post_coach_col_payload_reale_del_frontend_e_accettato() throws Exception {
        perform("/coach", adminToken, "post-coach.json", Map.of());
    }

    // POST /course -- CoursePayload (senza minParticipants) -> 201 (classe del 38).
    @Test
    void post_course_col_payload_reale_del_frontend_e_accettato() throws Exception {
        perform("/course", adminToken, "post-course.json",
                Map.of("courseTypeId", courseType.getId(), "coachId", coach.getId()));
    }

    // POST /dog -- DogPayload (senza owner: dal JWT) -> 201. Chiamante: un Membre attivo.
    @Test
    void post_dog_col_payload_reale_del_frontend_e_accettato() throws Exception {
        perform("/dog", memberToken, "post-dog.json", Map.of("breedId", breed.getId()));
    }

    // POST /acquired-skill -- validate (coach dal token). Qui NON si asserisce 201: la validazione di una
    // competenza dipende da regole di dominio (coach titolare, partecipazione del cane) estranee alla classe
    // @NotNull che questa guardia sorveglia. Il coach e' ACTIVE ma non titolare del cane -> 403 di dominio.
    // Ci basta: nel percorso del controller la bean-validation (400 su @NotNull(OnCreate) mancante) precede
    // il 403, quindi un campo omesso sarebbe comunque colto. Asserire 201 accoppierebbe la guardia del
    // *contratto di payload* a partecipazione/titolarita' -- la deriva che il ticket 42 vuole restringere
    // alla sola presenza-campo (spec: "codice di dominio previsto" ammesso).
    @Test
    void post_acquired_skill_col_payload_reale_del_frontend_non_e_rifiutato_come_malformato() throws Exception {
        int statusCode = mockMvc.perform(post("/acquired-skill")
                        .header("Authorization", "Bearer " + coachToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(feBody("post-acquired-skill.json",
                                Map.of("dogId", seededDog.getId(), "skillId", skill.getId()))))
                .andReturn().getResponse().getStatus();
        // Ne' 400 (campo mancante) ne' 500 (campo server-owned non forzato): il body reale del FE non e'
        // rifiutato come malformato. Un codice di dominio previsto (qui 403) e' ammesso.
        assertThat(statusCode).isNotEqualTo(400).isNotEqualTo(500);
    }

    /**
     * Guardia di contratto FE&harr;BE sui <b>PATH</b> (ticket 48). Sorella della guardia sui payload qui sopra,
     * stessa classe di difetto con una faccia nuova: <code>SkillService.getCatalog()</code> chiamava
     * <code>GET /skill</code>, che il backend <b>non instrada</b> (<code>/skill</code> esiste ma solo per
     * <code>POST</code> &rarr; <b>405</b>, non 404 &mdash; un path puo' esistere per un verbo e non per un
     * altro). L'errore era inghiottito dal chiamante, quindi il menu di validation de competence del coach
     * restava <b>sempre vuoto e silenzioso</b>. Il 42 copriva i payload, non i path.
     *
     * <p><b>Perche' l'HandlerMapping e non un probe MockMvc per endpoint:</b> qui si testa l'<b>instradamento</b>,
     * che e' cio' che era rotto, senza trascinare autorizzazione, bean-validation e dati di contesto &mdash; un
     * probe fallirebbe per ragioni <i>estranee</i> alla domanda «questo path esiste?». Inoltre un <code>404</code>
     * di risposta e' <b>ambiguo</b> (path non mappato <i>oppure</i> entita' inesistente: nel censimento del 48
     * <code>DELETE /coach/99</code> e un path inventato davano lo stesso codice), mentre
     * <code>getHandler()</code> risponde esattamente alla domanda. E il verbo sbagliato solleva
     * <code>HttpRequestMethodNotSupportedException</code>, che <b>e'</b> il caso <code>GET /skill</code>.
     *
     * <p><b>Perche' una fixture trascritta a mano:</b> i due applicativi sono repo git <b>indipendenti</b>, quindi
     * questo test non puo' leggere i <code>.ts</code> del frontend. Stesso vincolo e stessa soluzione delle
     * fixture di payload: header <code>SOURCE</code> + riga <code>VINCOLANTE</code> in
     * <code>fe-contracts/paths.txt</code>.
     *
     * <p><b>Perche' tutte le rotte e non solo quella rotta:</b> il valore della rete e' la <b>non-regressione</b>
     * sulle 43 che funzionano; asserire quella che sappiamo gia' rotta sarebbe un promemoria, non una guardia.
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
                // Il path esiste, ma NON per questo verbo: e' esattamente il 405 di GET /skill.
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

    /**
     * Righe utili di una fixture di contratto FE: scarta i commenti ({@code #} per {@code paths.txt},
     * {@code //} per le fixture JSON) e le righe vuote. I commenti dichiarano la fonte {@code .ts} e il
     * vincolo di aggiornamento: sono documentazione del contratto, non contratto.
     */
    private List<String> feContractLines(String fixture) throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/fe-contracts/" + fixture)) {
            if (in == null) {
                throw new IllegalStateException("Fixture di contratto FE assente: " + fixture);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#") && !line.startsWith("//"))
                    .map(line -> line.split("#")[0].strip())   // taglia il commento d'origine a fine riga
                    .toList();
        }
    }

    /**
     * Invia il body reale del FE (fixture) all'endpoint e asserisce il successo documentato (201): il body
     * e' accettato, cioe' nessun campo obbligatorio manca (400) e nessun campo server-owned resta non forzato
     * (500). L'invariante e' la presenza-campo, non l'uguaglianza della risposta.
     */
    private void perform(String path, String token, String fixture, Map<String, Object> refs) throws Exception {
        mockMvc.perform(post(path)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(feBody(fixture, refs)))
                .andExpect(status().isCreated());
    }

    /**
     * Carica la fixture del contratto FE dal classpath, scarta le righe d'intestazione {@code SOURCE}
     * (commenti {@code //}: dichiarano la fonte {@code .ts}, non fanno parte del body) e sostituisce i
     * riferimenti {@code {{chiave}}} con gli id dei dati seed. Il corpo restante e' esattamente la forma
     * che il service Angular invia.
     */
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
        // Fail-fast: un placeholder non risolto (chiave sbagliata nel test) darebbe JSON invalido -> 400
        // opaco, indistinguibile da un vero fallimento della guardia. Meglio rompere qui, con la causa.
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
