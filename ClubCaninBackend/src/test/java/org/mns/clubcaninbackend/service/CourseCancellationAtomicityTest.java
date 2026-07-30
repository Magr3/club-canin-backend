package org.mns.clubcaninbackend.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.CoachStatus;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Prova <b>comportamentale</b> dell'atomicita dichiarata dal ticket 30: se la cascata di annullamento
 * fallisce, la transizione di {@code courseStatus} verso {@code CANCELLED} <b>non</b> resta persistita
 * (rollback dell'intera transazione). Duale, lato séance, del {@code MemberSuspensionAtomicityTest} (15).
 *
 * <p>Non e {@code @Transactional}: la persistenza deve committare davvero, cosi il rollback del confine
 * {@code @Transactional} del service e osservabile in una lettura successiva. La cascata e costretta a
 * fallire mockando {@link ReservationDao#saveAll} perche lanci — il {@code save} del corso, gia avvenuto
 * nella stessa transazione, dev'essere annullato con essa.
 */
@SpringBootTest
@ActiveProfiles("test")
class CourseCancellationAtomicityTest {

    @Autowired CourseCancellationService service;
    @Autowired CourseDao courseDao;
    @Autowired CoachDao coachDao;
    @Autowired CourseTypeDao courseTypeDao;

    @MockitoBean ReservationDao reservationDao;

    private Integer courseId;
    private Integer coachId;
    private Integer courseTypeId;

    @AfterEach
    void cleanUp() {
        if (courseId != null) {
            courseDao.deleteById(courseId);
        }
        if (coachId != null) {
            coachDao.deleteById(coachId);
        }
        if (courseTypeId != null) {
            courseTypeDao.deleteById(courseTypeId);
        }
    }

    @Test
    void course_status_is_rolled_back_when_cascade_fails() {
        Coach coach = new Coach();
        coach.setFirstName("Sophie");
        coach.setLastName("Martin");
        coach.setEmail("atomic-coach@club.fr");
        coach.setPassword("password123");
        coach.setRegistrationDate(LocalDate.now());
        coach.setIsAdmin(false);
        coach.setStatus(CoachStatus.ACTIVE);
        coachId = coachDao.save(coach).getId();

        CourseType courseType = new CourseType();
        courseType.setName("Adulte");
        courseType.setDescription("Cours pour chien adulte");
        courseType.setAgeMin(0);
        courseType.setAgeMax(null);
        courseTypeId = courseTypeDao.save(courseType).getId();

        Course course = new Course();
        course.setDate(LocalDate.now().plusDays(10));
        course.setStartTime(LocalTime.of(9, 0));
        course.setEndTime(LocalTime.of(10, 0));
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMinParticipants(1);
        course.setMaxParticipants(8);
        course.setCoach(coach);
        course.setCourseType(courseType);
        courseId = courseDao.save(course).getId();

        // La cascata (saveAll delle prenotazioni annullate) esplode nel mezzo della transazione.
        when(reservationDao.saveAll(any())).thenThrow(new RuntimeException("cascata fallita"));

        course.setCourseStatus(CourseStatus.CANCELLED);
        assertThatThrownBy(() ->
                service.applyStatusTransition(course, CourseStatus.OPEN, course.getDate()))
                .isInstanceOf(RuntimeException.class);

        // Il save del corso, avvenuto prima del fallimento, e stato annullato: resta OPEN.
        assertThat(courseDao.findById(courseId).orElseThrow().getCourseStatus())
                .isEqualTo(CourseStatus.OPEN);
    }
}
