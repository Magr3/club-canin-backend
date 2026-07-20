package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.CourseConfirmedCount;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.dto.CatalogueItem;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.view.CourseView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@CrossOrigin
public class CourseController {

    protected CourseDao courseDao;
    protected ReservationDao reservationDao;

    @Autowired
    public CourseController(CourseDao courseDao, ReservationDao reservationDao) {
        this.courseDao = courseDao;
        this.reservationDao = reservationDao;
    }

    @GetMapping("/course/list")
    @JsonView(CourseView.class)
    public List<Course> getAllCourses() {
        return courseDao.findAll();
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

    @GetMapping("/course/{id}")
    @JsonView(CourseView.Detail.class)
    public ResponseEntity<Course> getCourse(@PathVariable int id) {
        Optional<Course> optionalCourse = courseDao.findById(id);

        if (optionalCourse.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return new ResponseEntity<>(optionalCourse.get(), HttpStatus.OK);
    }

    @PostMapping("/course")
    @IsAdmin
    @JsonView(CourseView.Detail.class)
    public ResponseEntity<Course> createCourse(@RequestBody @Validated(Course.OnCreate.class) Course courseToInsert) {
        courseToInsert.setId(null);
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

        courseToUpdate.setId(id);
        // courseType è immutabile: per cambiare tipo si ricrea il corso
        courseToUpdate.setCourseType(optionalCourse.get().getCourseType());

        courseDao.save(courseToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
