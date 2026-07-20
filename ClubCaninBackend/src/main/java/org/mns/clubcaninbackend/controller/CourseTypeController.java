package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.CourseTypeDao;
import org.mns.clubcaninbackend.model.CourseType;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.view.CourseTypeView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
public class CourseTypeController {

        protected CourseTypeDao courseTypeDao;

        @Autowired
        public CourseTypeController(CourseTypeDao courseTypeDao) {
            this.courseTypeDao = courseTypeDao;
        }

        @GetMapping("/course-type/list")
        @JsonView(CourseTypeView.class)
        public List<CourseType> getAllCourseType() {
            return courseTypeDao.findAll();
        }

        @GetMapping("/course-type/{id}")
        @JsonView(CourseTypeView.Detail.class)
        public ResponseEntity<CourseType> getCourseType(@PathVariable int id) {
            Optional<CourseType> optionalCourseType = courseTypeDao.findById(id);

            if (optionalCourseType.isEmpty()) {
                return new ResponseEntity<>(HttpStatus.NOT_FOUND);
            }

            return new ResponseEntity<>(optionalCourseType.get(), HttpStatus.OK);
        }


    @PostMapping("/course-type")
    @IsAdmin
    @JsonView(CourseTypeView.Detail.class)
    public ResponseEntity<CourseType> createCourseType(@RequestBody @Valid CourseType courseTypeToInsert) {
        courseTypeToInsert.setId(null);
        courseTypeDao.save(courseTypeToInsert);
        return new ResponseEntity<>(courseTypeToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/course-type/{id}")
    @IsAdmin
    public ResponseEntity<Void> deleteCourseType(@PathVariable int id) {
        Optional<CourseType> optionalCourseType = courseTypeDao.findById(id);

        if (optionalCourseType.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
        courseTypeDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/course-type/{id}")
    @IsAdmin
    public ResponseEntity<Void> updateCourseType(@PathVariable int id, @RequestBody @Valid CourseType courseTypeToUpdate) {
        Optional<CourseType> optionalCourseType = courseTypeDao.findById(id);

        if (optionalCourseType.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        courseTypeToUpdate.setId(id);
        courseTypeDao.save(courseTypeToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
