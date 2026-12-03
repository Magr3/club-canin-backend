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
 * Un body non valido da un utente loggato dava 401 invece di 400: l'errore passava da /error,
 * dove il JwtFilter non gira e la richiesta risultava non autenticata.
 * Questi test usano un server vero (RANDOM_PORT) perché con MockMvc il passaggio da /error non avviene.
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

    // ---- body non valido, utente loggato -> 400 ----

    @Test
    void authenticated_admin_with_validation_error_gets_400_with_api_error() throws Exception {
        ResponseEntity<String> response = post("/course", adminToken, "{}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(objectMapper.readTree(response.getBody()).path("message").asText()).isNotBlank();
    }

    // ---- JSON rotto, utente loggato -> 400 ----
    // Un'altra eccezione che passa da /error.

    @Test
    void authenticated_admin_with_malformed_json_gets_400_not_401() {
        ResponseEntity<String> response = post("/course", adminToken, "{");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ---- senza login -> sempre 401 ----

    @Test
    void unauthenticated_with_invalid_body_still_gets_401() {
        ResponseEntity<String> response = post("/course", null, "{}");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ---- loggato senza permessi, body valido -> 403 ----

    @Test
    void authenticated_non_admin_with_valid_body_still_gets_403() {
        String validBody = """
                {"date":"%s","courseStatus":"OPEN","maxParticipants":8,
                 "startTime":"09:00:00","endTime":"10:00:00","coach":{"id":%d},"courseType":{"id":%d}}
                """.formatted(LocalDate.now().plusDays(10), coach.getId(), courseType.getId());

        ResponseEntity<String> response = post("/course", memberToken, validBody);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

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
