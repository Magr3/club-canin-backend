package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.CourseType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test d'integrazione sullo <b>status di un errore su endpoint autenticato</b> (bug 40). Un body invalido
 * da utente autenticato tornava <b>401</b> invece di 400: la validazione risolve a 400 via {@code sendError}
 * &rarr; parte un ERROR dispatch verso {@code /error} &rarr; il {@code JwtFilter} salta gli ERROR dispatch,
 * quindi sul {@code /error} il {@code SecurityContext} e vuoto &rarr; {@code anyRequest().authenticated()}
 * rifiuta &rarr; l'{@code authenticationEntryPoint} sovrascrive il 400 con un 401. E una <b>classe</b> di bug:
 * <i>ogni</i> errore ri-processato via {@code /error} arriva mascherato.
 *
 * <p><b>Perche container reale (RANDOM_PORT) e non MockMvc.</b> MockMvc <i>non</i> esegue l'ERROR dispatch del
 * servlet container: risolve l'eccezione a 400 nel DispatcherServlet e si ferma, quindi non riproduce affatto
 * il mascheramento a 401 e un test MockMvc su questo sarebbe verde a prescindere dal fix (il «verde mockato» che
 * ci ha gia ingannati col bug 38). Solo un container vero ri-dispatcha verso {@code /error} e fa emergere il 401,
 * quindi solo qui il test <i>prova</i> davvero che la classe e chiusa e non la singola istanza.</p>
 *
 * <p>Il fix combina l'advice sulla validazione (contratto d'errore 400 esplicito, {@code ApiError}) con
 * {@code /error} {@code permitAll} (difesa per costruzione: l'entry point non deve rispondere 401 quando sta
 * ri-processando un errore gia determinato). I quattro casi:</p>
 * <ul>
 *   <li>validazione (bean-validation) da autenticato &rarr; 400 + {@code ApiError} (copre l'advice);</li>
 *   <li>JSON sintatticamente rotto da autenticato &rarr; 400: <i>altra</i> eccezione, stesso percorso {@code /error} (copre A);</li>
 *   <li>stesso body invalido da <b>non autenticato</b> &rarr; ancora 401: il fix non ha spostato il problema;</li>
 *   <li>autenticato <b>senza permessi</b> &rarr; ancora 403: l'entry point non interferisce con l'autorizzazione.</li>
 * </ul>
 *
 * <p>Con RANDOM_PORT il server gira su un altro thread: niente {@code @Transactional} (non vedrebbe i dati non
 * committati) — i dati si creano via DAO e si ripuliscono in {@code @AfterEach}.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ValidationErrorStatusControllerTest {

    @LocalServerPort int port;
    @Autowired TestRestTemplate rest;
    @Autowired ObjectMapper objectMapper;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AppUserDao appUserDao;
    @Autowired CoachDao coachDao;
    @Autowired CourseTypeDao courseTypeDao;

    private static final String PASSWORD = "password123";
    private static final String ADMIN_EMAIL = "admin-40@club.fr";
    private static final String MEMBER_EMAIL = "membre-40@club.fr";
    private static final String COACH_EMAIL = "coach-40@club.fr";

    private String adminToken;
    private String memberToken;
    private Coach coach;
    private CourseType courseType;

    @BeforeEach
    void setUp() {
        AppUser admin = new AppUser();
        admin.setFirstName("Alice");
        admin.setLastName("Responsable");
        admin.setEmail(ADMIN_EMAIL);
        admin.setPassword(passwordEncoder.encode(PASSWORD));
        admin.setRegistrationDate(LocalDate.now());
        admin.setIsAdmin(true);
        appUserDao.save(admin);
        adminToken = login(ADMIN_EMAIL);

        memberToken = registerAndLogin(MEMBER_EMAIL);

        coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail(COACH_EMAIL);
        coach.setPassword(passwordEncoder.encode(PASSWORD));
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coachDao.save(coach);

        courseType = new CourseType();
        courseType.setName("Adulte 40");
        courseType.setDescription("Cours pour chien adulte");
        courseType.setAgeMin(0);
        courseType.setAgeMax(null);
        courseTypeDao.save(courseType);
    }

    @AfterEach
    void tearDown() {
        courseTypeDao.deleteById(courseType.getId());
        appUserDao.deleteById(coach.getId());
        appUserDao.findByEmail(MEMBER_EMAIL).ifPresent(m -> appUserDao.deleteById(m.getId()));
        appUserDao.findByEmail(ADMIN_EMAIL).ifPresent(a -> appUserDao.deleteById(a.getId()));
    }

    // ---- (advice) validazione fallita da utente autenticato -> 400 con ApiError, non 401 ----

    @Test
    void authenticated_admin_with_validation_error_gets_400_with_api_error() throws Exception {
        ResponseEntity<String> response = post("/course", adminToken, "{}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(objectMapper.readTree(response.getBody()).path("message").asText()).isNotBlank();
    }

    // ---- (A) JSON sintatticamente rotto da utente autenticato -> 400, non 401 ----
    // Eccezione DIVERSA (HttpMessageNotReadableException) sullo STESSO percorso /error: prova che il
    // fix ha chiuso la classe, non solo il caso della bean-validation.

    @Test
    void authenticated_admin_with_malformed_json_gets_400_not_401() {
        ResponseEntity<String> response = post("/course", adminToken, "{");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ---- Non autenticato, stesso body invalido -> ancora 401 (il fix non ha spostato il problema) ----

    @Test
    void unauthenticated_with_invalid_body_still_gets_401() {
        ResponseEntity<String> response = post("/course", null, "{}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ---- Autenticato ma senza permessi (membre su endpoint admin), body VALIDO -> ancora 403 ----
    // Body valido cosi la validazione passa e l'unica porta che decide e l'autorizzazione: l'entry
    // point (401) non deve interferire con l'access-denied (403).

    @Test
    void authenticated_non_admin_with_valid_body_still_gets_403() {
        String validBody = """
                {"date":"%s","courseStatus":"OPEN","maxParticipants":8,
                 "startTime":"09:00:00","endTime":"10:00:00","coach":{"id":%d},"courseType":{"id":%d}}
                """.formatted(LocalDate.now().plusDays(10), coach.getId(), courseType.getId());

        ResponseEntity<String> response = post("/course", memberToken, validBody);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    // ---- helper HTTP verso il container reale ----

    private ResponseEntity<String> post(String path, String token, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange(url(path), HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
    }

    private String login(String email) {
        ResponseEntity<String> response = rest.exchange(url("/api/auth/login"), HttpMethod.POST,
                json("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, PASSWORD)), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return readToken(response.getBody());
    }

    private String registerAndLogin(String email) {
        ResponseEntity<String> response = rest.exchange(url("/api/auth/register"), HttpMethod.POST,
                json("""
                        {"firstName":"Marie","lastName":"Curie","email":"%s","password":"%s","phoneNumber":"0612345678"}
                        """.formatted(email, PASSWORD)), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return login(email);
    }

    private HttpEntity<String> json(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    private String readToken(String body) {
        try {
            return objectMapper.readTree(body).get("token").asText();
        } catch (Exception e) {
            throw new IllegalStateException("Token non leggibile dalla risposta di login", e);
        }
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}
