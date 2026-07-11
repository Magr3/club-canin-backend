package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.view.CourseView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
public class CourseController {

    protected CourseDao courseDao;

    @Autowired
    public CourseController(CourseDao courseDao) {
        this.courseDao = courseDao;
    }

    @GetMapping("/course/list")
    @JsonView(CourseView.class)
    public List<Course> getAllCourses() {
        return courseDao.findAll();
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
    @JsonView(CourseView.Detail.class)
    public ResponseEntity<Course> createCourse(@RequestBody @Validated(Course.OnCreate.class) Course courseToInsert) {
        courseToInsert.setId(null);
        courseDao.save(courseToInsert);
        return new ResponseEntity<>(courseToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/course/{id}")
    public ResponseEntity<Void> deleteCourse(@PathVariable int id) {
        Optional<Course> optionalCourse = courseDao.findById(id);

        if (optionalCourse.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        courseDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/course/{id}")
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
