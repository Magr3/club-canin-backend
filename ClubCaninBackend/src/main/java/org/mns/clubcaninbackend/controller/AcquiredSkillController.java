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
     * Nessuna superficie di LETTURA su /acquired-skill (ticket 49, blocco C). Le due GET dello
     * scaffolding — /acquired-skill/list e /acquired-skill/{dogId}/{skillId} — erano `authenticated`
     * senza gate di ruolo ne scoping: QUALUNQUE socio leggeva le competenze di tutti i cani del club,
     * cioe' i progressi degli animali altrui. Nessun consumatore frontend (fe-contracts/paths.txt non
     * le elenca): erano orfane, ma il difetto e' di sicurezza, non di codice morto.
     *
     * Le competenze di un cane restano leggibili dalle superfici che le SCOPANO gia':
     * GET /dog/detail/{id} (@IsAdmin, projection AdminDogAcquiredSkill, ticket 33) e
     * GET /course/{id}/participants (coach titolare, ticket 19). Chi ha bisogno del dato lo ottiene
     * gia' dal proprio perimetro; riaprire una lettura globale significherebbe rimetterlo fuori.
     */

    /**
     * Valida una competenza acquisita da un cane (C5, ADR-0005: il feedback del coach è un
     * {@code AcquiredSkill}, non un commento libero). Aperto ad <b>admin OR coach titolare</b>: la
     * regola d'autorizzazione — coach <b>e data</b> dal server per un coach chiamante (mai dal body),
     * verifica di partecipazione, coach {@code ACTIVE} — vive nel {@link AcquiredSkillService}.
     * 403 se non autorizzato / séance altrui / coach INACTIVE / Membre; 409 se la coppia
     * {@code (dog, skill)} esiste già; 401 anonimo; 400 sul solo percorso admin (coach o data mancante,
     * data nel futuro).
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
