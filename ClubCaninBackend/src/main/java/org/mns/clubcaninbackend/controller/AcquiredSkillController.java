package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.AcquiredSkillDao;
import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.view.AcquiredSkillView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
public class AcquiredSkillController {

    protected AcquiredSkillDao acquiredSkillDao;

    @Autowired
    public AcquiredSkillController(AcquiredSkillDao acquiredSkillDao) {
        this.acquiredSkillDao = acquiredSkillDao;
    }

    @GetMapping("/acquired-skill/list")
    @JsonView(AcquiredSkillView.class)
    public List<AcquiredSkill> getAllAcquiredSkills() {
        return acquiredSkillDao.findAll();
    }

    @GetMapping("/acquired-skill/{dogId}/{skillId}")
    @JsonView(AcquiredSkillView.class)
    public ResponseEntity<AcquiredSkill> getAcquiredSkill(@PathVariable int dogId, @PathVariable int skillId) {
        AcquiredSkill.Key key = new AcquiredSkill.Key(dogId, skillId);
        Optional<AcquiredSkill> optionalAcquiredSkill = acquiredSkillDao.findById(key);

        if (optionalAcquiredSkill.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return new ResponseEntity<>(optionalAcquiredSkill.get(), HttpStatus.OK);
    }

    @PostMapping("/acquired-skill")
    @IsAdmin
    @JsonView(AcquiredSkillView.class)
    public ResponseEntity<AcquiredSkill> createAcquiredSkill(@RequestBody @Validated(AcquiredSkill.OnCreate.class) AcquiredSkill acquiredSkillToInsert) {
        AcquiredSkill.Key key = new AcquiredSkill.Key(
                acquiredSkillToInsert.getDog().getId(),
                acquiredSkillToInsert.getSkill().getId()
        );

        if (acquiredSkillDao.findById(key).isPresent()) {
            return new ResponseEntity<>(HttpStatus.CONFLICT);
        }

        acquiredSkillToInsert.setId(key);
        acquiredSkillDao.save(acquiredSkillToInsert);
        return new ResponseEntity<>(acquiredSkillToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/acquired-skill/{dogId}/{skillId}")
    @IsAdmin
    public ResponseEntity<Void> deleteAcquiredSkill(@PathVariable int dogId, @PathVariable int skillId) {
        AcquiredSkill.Key key = new AcquiredSkill.Key(dogId, skillId);
        Optional<AcquiredSkill> optionalAcquiredSkill = acquiredSkillDao.findById(key);

        if (optionalAcquiredSkill.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        acquiredSkillDao.deleteById(key);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/acquired-skill/{dogId}/{skillId}")
    @IsAdmin
    public ResponseEntity<Void> updateAcquiredSkill(@PathVariable int dogId, @PathVariable int skillId, @RequestBody @Validated(AcquiredSkill.OnUpdate.class) AcquiredSkill acquiredSkillToUpdate) {
        AcquiredSkill.Key key = new AcquiredSkill.Key(dogId, skillId);
        Optional<AcquiredSkill> optionalAcquiredSkill = acquiredSkillDao.findById(key);

        if (optionalAcquiredSkill.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        acquiredSkillToUpdate.setId(key);
        acquiredSkillToUpdate.setDog(optionalAcquiredSkill.get().getDog());
        acquiredSkillToUpdate.setSkill(optionalAcquiredSkill.get().getSkill());
        acquiredSkillToUpdate.setAcquisitionDate(optionalAcquiredSkill.get().getAcquisitionDate());

        acquiredSkillDao.save(acquiredSkillToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
