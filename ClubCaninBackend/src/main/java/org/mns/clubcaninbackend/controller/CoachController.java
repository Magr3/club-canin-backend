package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.CoachStatus;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.service.CoachLifecycleService;
import org.mns.clubcaninbackend.service.EmailAlreadyUsedException;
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
    protected AppUserDao appUserDao;
    protected PasswordEncoder passwordEncoder;
    protected CoachLifecycleService coachLifecycleService;

    @Autowired
    public CoachController(CoachDao coachDao, AppUserDao appUserDao,
                           PasswordEncoder passwordEncoder,
                           CoachLifecycleService coachLifecycleService) {
        this.coachDao = coachDao;
        this.appUserDao = appUserDao;
        this.passwordEncoder = passwordEncoder;
        this.coachLifecycleService = coachLifecycleService;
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
        // Unicita' dell'email: verificata QUI, come fa gia' POST /api/auth/register (AuthController).
        // Senza, la violazione dell'indice UNIQUE su app_user.email risaliva come DataIntegrityViolation
        // che il DataIntegrityExceptionHandler rilancia deliberatamente per le violazioni NON-FK -> 500,
        // mentre il formulaire admin ha da sempre un ramo 409 «email deja utilisee» che restava codice
        // morto. Il controllo e' su AppUserDao, non sul DAO del sottotipo: l'email e' unica su TUTTI gli
        // AppUser (socio, coach, admin), non per tipo.
        // Il 409 porta il suo {message} (ApiError), non e nudo (ticket 50): un 409 senza corpo obbliga il
        // frontend a indovinare la causa, ed e' esattamente cio' che il blocco B del 49 ha smesso di fare.
        // Stesso testo del duale su /member: la collisione e' su TUTTI gli AppUser, non per tipo.
        if (appUserDao.existsByEmail(coachToInsert.getEmail())) {
            throw new EmailAlreadyUsedException(
                    "Cette adresse email est déjà utilisée par un autre compte.");
        }
        coachToInsert.setIsAdmin(false);
        // Un coach nasce sempre ACTIVE (come isAdmin=false): un eventuale valore nel body e' ignorato.
        coachToInsert.setStatus(CoachStatus.ACTIVE);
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

        // previousStatus dal record DB prima di sovrascrivere: la disattivazione scatta sulla
        // transizione (ACTIVE -> INACTIVE), non sullo stato finale. status arriva dal body ed e'
        // l'unico punto di transizione del ciclo di vita del coach.
        CoachStatus previousStatus = optionalCoach.get().getStatus();

        coachToUpdate.setId(id);
        coachToUpdate.setEmail(optionalCoach.get().getEmail());
        coachToUpdate.setPassword(optionalCoach.get().getPassword());
        coachToUpdate.setRegistrationDate(optionalCoach.get().getRegistrationDate());
        coachToUpdate.setIsAdmin(optionalCoach.get().getIsAdmin());

        // La persistenza e la guardia della disattivazione (409 se seance a venir) vivono nel metier,
        // nella stessa transazione, mai inline qui.
        coachLifecycleService.applyStatusTransition(coachToUpdate, previousStatus);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
