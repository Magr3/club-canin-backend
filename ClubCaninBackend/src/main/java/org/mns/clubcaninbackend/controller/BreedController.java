package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.BreedDao;
import org.mns.clubcaninbackend.model.Breed;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.view.BreedView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
public class BreedController {

    protected BreedDao breedDao;

    @Autowired
    public BreedController(BreedDao breedDao) {
        this.breedDao = breedDao;
    }

    @GetMapping("/breed/list")
    @JsonView(BreedView.class)
    public List<Breed> getAllBreeds() {
        return breedDao.findAll();
    }

    @GetMapping("/breed/{id}")
    @JsonView(BreedView.class)
    public ResponseEntity<Breed> getBreed(@PathVariable int id) {
        Optional<Breed> optionalBreed = breedDao.findById(id);

        if (optionalBreed.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return new ResponseEntity<>(optionalBreed.get(), HttpStatus.OK);
    }

    @PostMapping("/breed")
    @IsAdmin
    @JsonView(BreedView.class)
    public ResponseEntity<Breed> createBreed(@RequestBody @Valid Breed breedToInsert) {
        breedToInsert.setId(null);
        breedDao.save(breedToInsert);
        return new ResponseEntity<>(breedToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/breed/{id}")
    @IsAdmin
    public ResponseEntity<Void> deleteBreed(@PathVariable int id) {
        Optional<Breed> optionalBreed = breedDao.findById(id);

        if (optionalBreed.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
        breedDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/breed/{id}")
    @IsAdmin
    public ResponseEntity<Void> updateBreed(@PathVariable int id, @RequestBody @Valid Breed breedToUpdate) {
        Optional<Breed> optionalBreed = breedDao.findById(id);

        if (optionalBreed.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        breedToUpdate.setId(id);
        breedDao.save(breedToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
