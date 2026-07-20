package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.SkillDao;
import org.mns.clubcaninbackend.model.Skill;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.view.SkillView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
public class SkillController {

    protected SkillDao skillDao;

    @Autowired
    public SkillController(SkillDao skillDao) {
        this.skillDao = skillDao;
    }

    @GetMapping("/skill/list")
    @JsonView(SkillView.class)
    public List<Skill> getAllSkills() {
        return skillDao.findAll();
    }

    @GetMapping("/skill/{id}")
    @JsonView(SkillView.class)
    public ResponseEntity<Skill> getSkill(@PathVariable int id) {
        Optional<Skill> optionalSkill = skillDao.findById(id);

        if (optionalSkill.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return new ResponseEntity<>(optionalSkill.get(), HttpStatus.OK);
    }

    @PostMapping("/skill")
    @IsAdmin
    @JsonView(SkillView.class)
    public ResponseEntity<Skill> createSkill(@RequestBody @Valid Skill skillToInsert) {
        skillToInsert.setId(null);
        skillDao.save(skillToInsert);
        return new ResponseEntity<>(skillToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/skill/{id}")
    @IsAdmin
    public ResponseEntity<Void> deleteSkill(@PathVariable int id) {
        Optional<Skill> optionalSkill = skillDao.findById(id);

        if (optionalSkill.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
        skillDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/skill/{id}")
    @IsAdmin
    public ResponseEntity<Void> updateSkill(@PathVariable int id, @RequestBody @Valid Skill skillToUpdate) {
        Optional<Skill> optionalSkill = skillDao.findById(id);

        if (optionalSkill.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        skillToUpdate.setId(id);
        skillDao.save(skillToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
