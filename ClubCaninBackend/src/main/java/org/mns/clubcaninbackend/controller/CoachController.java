package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.view.AppUserView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
@IsAdmin
public class CoachController {

    protected CoachDao coachDao;
    protected PasswordEncoder passwordEncoder;

    @Autowired
    public CoachController(CoachDao coachDao, PasswordEncoder passwordEncoder) {
        this.coachDao = coachDao;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/coach/list")
    @JsonView(AppUserView.class)
    public List<Coach> getAllCoaches() {
        return coachDao.findAll();
    }

    @GetMapping("/coach/{id}")
    @JsonView(AppUserView.class)
    public ResponseEntity<Coach> getCoach(@PathVariable int id) {
        Optional<Coach> optionalCoach = coachDao.findById(id);

        if (optionalCoach.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return new ResponseEntity<>(optionalCoach.get(), HttpStatus.OK);
    }

    @PostMapping("/coach")
    @JsonView(AppUserView.class)
    public ResponseEntity<Coach> createCoach(@RequestBody @Validated(AppUser.OnCreate.class) Coach coachToInsert) {
        coachToInsert.setId(null);
        coachToInsert.setIsAdmin(false);
        coachToInsert.setPassword(passwordEncoder.encode(coachToInsert.getPassword()));
        coachDao.save(coachToInsert);
        return new ResponseEntity<>(coachToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/coach/{id}")
    public ResponseEntity<Void> deleteCoach(@PathVariable int id) {
        Optional<Coach> optionalCoach = coachDao.findById(id);

        if (optionalCoach.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        coachDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/coach/{id}")
    public ResponseEntity<Void> updateCoach(@PathVariable int id, @RequestBody @Validated(AppUser.OnUpdate.class) Coach coachToUpdate) {
        Optional<Coach> optionalCoach = coachDao.findById(id);

        if (optionalCoach.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        coachToUpdate.setId(id);
        coachToUpdate.setEmail(optionalCoach.get().getEmail());
        coachToUpdate.setPassword(optionalCoach.get().getPassword());
        coachToUpdate.setRegistrationDate(optionalCoach.get().getRegistrationDate());
        coachToUpdate.setIsAdmin(optionalCoach.get().getIsAdmin());

        coachDao.save(coachToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
