package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.CourseConfirmedCount;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.dto.CatalogueItem;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.service.CoachLifecycleService;
import org.mns.clubcaninbackend.view.CourseView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@CrossOrigin
public class CourseController {

    protected CourseDao courseDao;
    protected ReservationDao reservationDao;
    protected CoachLifecycleService coachLifecycleService;

    @Autowired
    public CourseController(CourseDao courseDao, ReservationDao reservationDao,
                            CoachLifecycleService coachLifecycleService) {
        this.courseDao = courseDao;
        this.reservationDao = reservationDao;
        this.coachLifecycleService = coachLifecycleService;
    }

    /** L'id del coach di destinazione dal corpo della richiesta, o null se assente. */
    private static Integer coachIdOf(Course course) {
        Coach coach = course.getCoach();
        return coach == null ? null : coach.getId();
    }

    /**
     * Catalogo pubblico (nessun login): elenco delle seance in forma data-minimized, con
     * {@code freePlaces = maxParticipants - CONFIRMED} calcolato server-side. Non espone
     * partecipanti ne proprietari (RGPD). I posti liberi vengono da UNA query aggregata di
     * conteggio (no N+1), poi mappata per corso.
     */
    @GetMapping("/course/catalogue")
    public List<CatalogueItem> getCatalogue() {
        Map<Integer, Long> confirmedByCourse = reservationDao.countConfirmedByCourse().stream()
                .collect(Collectors.toMap(
                        CourseConfirmedCount::getCourseId, CourseConfirmedCount::getConfirmedCount));

        return courseDao.findAll().stream()
                .map(course -> CatalogueItem.of(
                        course, confirmedByCourse.getOrDefault(course.getId(), 0L)))
                .toList();
    }

    @PostMapping("/course")
    @IsAdmin
    @JsonView(CourseView.Detail.class)
    public ResponseEntity<Course> createCourse(@RequestBody @Validated(Course.OnCreate.class) Course courseToInsert) {
        courseToInsert.setId(null);
        // Un coach INACTIVE non e' assegnabile a una nuova seance (422): invariante server-side.
        coachLifecycleService.assertAssignable(coachIdOf(courseToInsert));
        courseDao.save(courseToInsert);
        return new ResponseEntity<>(courseToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/course/{id}")
    @IsAdmin
    public ResponseEntity<Void> deleteCourse(@PathVariable int id) {
        Optional<Course> optionalCourse = courseDao.findById(id);

        if (optionalCourse.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        courseDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/course/{id}")
    @IsAdmin
    public ResponseEntity<Void> updateCourse(@PathVariable int id, @RequestBody @Validated(Course.OnUpdate.class) Course courseToUpdate) {
        Optional<Course> optionalCourse = courseDao.findById(id);

        if (optionalCourse.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        // Guardia solo se il coach cambia davvero: un coach INACTIVE non e' assegnabile (422). Non si
        // blocca l'editing di un corso storico che conserva il suo coach (poi divenuto INACTIVE).
        Integer newCoachId = coachIdOf(courseToUpdate);
        if (!Objects.equals(newCoachId, coachIdOf(optionalCourse.get()))) {
            coachLifecycleService.assertAssignable(newCoachId);
        }

        courseToUpdate.setId(id);
        // courseType è immutabile: per cambiare tipo si ricrea il corso
        courseToUpdate.setCourseType(optionalCourse.get().getCourseType());

        courseDao.save(courseToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
