package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.BreedDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.dao.MessageDao;
import org.mns.clubcaninbackend.dao.MessageThreadDao;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Breed;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;
import org.mns.clubcaninbackend.model.Message;
import org.mns.clubcaninbackend.model.MessageThread;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Le @JsonView funzionano solo se DEFAULT_VIEW_INCLUSION è false (un campo senza @JsonView viene escluso).
 * È già il default, ma l'ho scritto in application.properties: questi due test falliscono se un giorno cambia.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DefaultViewInclusionInvariantTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired AppUserDao appUserDao;
    @Autowired CoachDao coachDao;
    @Autowired BreedDao breedDao;
    @Autowired CourseTypeDao courseTypeDao;
    @Autowired CourseDao courseDao;
    @Autowired MessageThreadDao messageThreadDao;
    @Autowired MessageDao messageDao;

    private static final String PASSWORD = "password123";
    private static final String SECRET_CONTENT = "CONTENU_SECRET_DU_MESSAGE_CANARY";

    // ---- 1: la feature è disattivata nell'ObjectMapper ----

    @Test
    void default_view_inclusion_is_disabled_on_injected_mapper() {
        assertThat(objectMapper.isEnabled(MapperFeature.DEFAULT_VIEW_INCLUSION)).isFalse();
    }

    // ---- 2: un campo senza @JsonView non esce da un endpoint reale ----

    @Test
    void unannotated_field_absent_under_active_view_on_real_endpoint() throws Exception {
        String memberToken = registerAndLogin("owner@club.fr");
        AppUser member = appUserDao.findByEmail("owner@club.fr").orElseThrow();

        // Coach con il suo corso (il coach compare nella vista Detail della prenotazione).
        Coach coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("coach@club.fr");
        coach.setPassword("x");
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coachDao.save(coach);

        CourseType type = new CourseType();
        type.setName("Adulte");
        type.setDescription("Cours pour chien adulte");
        type.setAgeMin(0);
        type.setAgeMax(null);
        courseTypeDao.save(type);

        Course course = new Course();
        course.setDate(LocalDate.now().plusMonths(2));
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(1);
        course.setMaxParticipants(8);
        course.setCoach(coach);
        course.setCourseType(type);
        courseDao.save(course);

        // Il coach ha dei messaggi in sentMessages (campo senza @JsonView).
        MessageThread thread = new MessageThread();
        thread.setUserLow(coach.getId() < member.getId() ? coach : member);
        thread.setUserHigh(coach.getId() < member.getId() ? member : coach);
        thread.setLastMessageAt(LocalDateTime.now());
        messageThreadDao.save(thread);

        Message message = new Message();
        message.setThread(thread);
        message.setSender(coach);
        message.setContent(SECRET_CONTENT);
        message.setSentAt(LocalDateTime.now());
        messageDao.save(message);

        // Il socio prenota il suo cane al corso del coach.
        int breedId = breedDao.save(newBreed()).getId();
        int dogId = createDog(memberToken, breedId);
        book(memberToken, course.getId(), dogId).andExpect(status().isCreated());

        // Il dettaglio mostra il coach ma non i suoi sentMessages.
        mockMvc.perform(get("/reservation/%d/%d".formatted(course.getId(), dogId))
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isOk())
                // il coach c'è...
                .andExpect(jsonPath("$.course.coach.firstName").value("Sophie"))
                // ...ma i suoi messaggi no.
                .andExpect(content().string(not(containsString("sentMessages"))))
                .andExpect(content().string(not(containsString(SECRET_CONTENT))));
    }

    // ---- helper ----

    private Breed newBreed() {
        Breed breed = new Breed();
        breed.setName("Labrador");
        return breed;
    }

    private String registerAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Marie","lastName":"Curie","email":"%s","password":"%s","phoneNumber":"0612345678"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isCreated());

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private int createDog(String token, int breedId) throws Exception {
        MvcResult result = mockMvc.perform(post("/dog")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Rex","sex":"MALE","dateOfBirth":"2022-01-01","breed":{"id":%d}}
                                """.formatted(breedId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asInt();
    }

    private ResultActions book(String token, int courseId, int dogId) throws Exception {
        return mockMvc.perform(post("/reservation")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"course":{"id":%d},"dog":{"id":%d}}
                        """.formatted(courseId, dogId)));
    }
}
