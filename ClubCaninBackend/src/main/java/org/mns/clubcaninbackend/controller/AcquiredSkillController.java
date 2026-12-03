package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.AcquiredSkillDao;
import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.mns.clubcaninbackend.security.AppUserDetails;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.service.AcquiredSkillService;
import org.mns.clubcaninbackend.view.AcquiredSkillView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@RestController
@CrossOrigin
public class AcquiredSkillController {

    protected AcquiredSkillDao acquiredSkillDao;
    protected AcquiredSkillService acquiredSkillService;

    @Autowired
    public AcquiredSkillController(AcquiredSkillDao acquiredSkillDao,
                                   AcquiredSkillService acquiredSkillService) {
        this.acquiredSkillDao = acquiredSkillDao;
        this.acquiredSkillService = acquiredSkillService;
    }

    /*
     * Niente GET su /acquired-skill: esponevano le competenze di tutti i cani a qualsiasi utente loggato.
     * Le competenze si leggono già da /dog/detail/{id} (admin) e /course/{id}/participants (coach).
     */

    /**
     * Valida una competenza acquisita da un cane. Possono farlo l'admin o il coach della séance:
     * per un coach, coach e data li decide il server (mai dal body). Controlli in AcquiredSkillService.
     */
    @PostMapping("/acquired-skill")
    @JsonView(AcquiredSkillView.class)
    public ResponseEntity<AcquiredSkill> createAcquiredSkill(
            @RequestBody @Validated(AcquiredSkill.OnCreate.class) AcquiredSkill acquiredSkillToInsert,
            @AuthenticationPrincipal AppUserDetails principal) {
        AcquiredSkill saved = acquiredSkillService.validate(
                acquiredSkillToInsert, principal.getAppUser());
        return new ResponseEntity<>(saved, HttpStatus.CREATED);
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
