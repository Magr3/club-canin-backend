package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.DogDao;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.security.AppUserDetails;
import org.mns.clubcaninbackend.security.IsActiveMember;
import org.mns.clubcaninbackend.view.DogView;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

/**
 * CRUD dei cani limitato al proprietario. Il proprietario (owner) e sempre ricavato dal JWT,
 * mai da un id nel body: il server verifica la proprieta dell'oggetto e risponde 403 su un cane
 * altrui (anti-IDOR). L'eta del cane e derivata da dateOfBirth alla lettura (mai persistita).
 */
@RestController
@CrossOrigin
public class DogController {

    private final DogDao dogDao;

    public DogController(DogDao dogDao) {
        this.dogDao = dogDao;
    }

    /** Il Member autenticato. Un account non-Member (Coach/Admin) non possiede cani: 403. */
    private Member currentOwner(AppUserDetails principal) {
        AppUser appUser = principal.getAppUser();
        if (!(appUser instanceof Member member)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return member;
    }

    @GetMapping("/dog")
    @JsonView(DogView.Detail.class)
    public List<Dog> getMyDogs(@AuthenticationPrincipal AppUserDetails principal) {
        return dogDao.findByOwner(currentOwner(principal));
    }

    @GetMapping("/dog/{id}")
    @JsonView(DogView.Detail.class)
    public ResponseEntity<Dog> getDog(@PathVariable int id,
                                      @AuthenticationPrincipal AppUserDetails principal) {
        Member owner = currentOwner(principal);
        Optional<Dog> optionalDog = dogDao.findById(id);

        if (optionalDog.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
        if (!optionalDog.get().isOwnedBy(owner)) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }
        return new ResponseEntity<>(optionalDog.get(), HttpStatus.OK);
    }

    @PostMapping("/dog")
    @IsActiveMember
    @JsonView(DogView.Detail.class)
    public ResponseEntity<Dog> createDog(@RequestBody @Validated(Dog.OnCreate.class) Dog dogToInsert,
                                         @AuthenticationPrincipal AppUserDetails principal) {
        dogToInsert.setId(null);
        dogToInsert.setOwner(currentOwner(principal));   // owner dal JWT, mai dal body
        dogDao.save(dogToInsert);
        return new ResponseEntity<>(dogToInsert, HttpStatus.CREATED);
    }

    @PutMapping("/dog/{id}")
    @IsActiveMember
    public ResponseEntity<Void> updateDog(@PathVariable int id,
                                          @RequestBody @Validated(Dog.OnUpdate.class) Dog dogToUpdate,
                                          @AuthenticationPrincipal AppUserDetails principal) {
        Member owner = currentOwner(principal);
        Optional<Dog> optionalDog = dogDao.findById(id);

        if (optionalDog.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
        Dog existing = optionalDog.get();
        if (!existing.isOwnedBy(owner)) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }

        dogToUpdate.setId(id);
        dogToUpdate.setOwner(existing.getOwner());   // proprietario immutabile
        dogToUpdate.setBreed(existing.getBreed());
        dogDao.save(dogToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @DeleteMapping("/dog/{id}")
    @IsActiveMember
    public ResponseEntity<Void> deleteDog(@PathVariable int id,
                                          @AuthenticationPrincipal AppUserDetails principal) {
        Member owner = currentOwner(principal);
        Optional<Dog> optionalDog = dogDao.findById(id);

        if (optionalDog.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
        if (!optionalDog.get().isOwnedBy(owner)) {
            return new ResponseEntity<>(HttpStatus.FORBIDDEN);
        }

        dogDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
