package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.DogDao;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.view.DogView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
public class DogController {

    protected DogDao dogDao;

    @Autowired
    public DogController(DogDao dogDao) {
        this.dogDao = dogDao;
    }

    @GetMapping("/dog/list")
    @JsonView(DogView.class)
    public List<Dog> getAllDogs() {
        return dogDao.findAll();
    }


    @GetMapping("/dog/{id}")
    @JsonView(DogView.Detail.class)
    public ResponseEntity<Dog> getDog(@PathVariable int id) {
        Optional<Dog> optionalDog = dogDao.findById(id);

        if (optionalDog.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return new ResponseEntity<>(optionalDog.get(), HttpStatus.OK);
    }


    @PostMapping("/dog")
    @JsonView(DogView.Detail.class)
    public ResponseEntity<Dog> createDog(@RequestBody  @Validated(Dog.OnCreate.class) Dog dogToInsert) {
        dogToInsert.setId(null);
        dogDao.save(dogToInsert);
        return new ResponseEntity<>(dogToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/dog/{id}")
    public ResponseEntity<Void> deleteDog(@PathVariable int id) {
        Optional<Dog> optionalDog = dogDao.findById(id);

        if (optionalDog.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        dogDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }


    @PutMapping("/dog/{id}")
    public ResponseEntity<Void> updateDog(@PathVariable int id, @RequestBody @Validated(Dog.OnUpdate.class) Dog dogToUpdate) {
        Optional<Dog> optionalDog = dogDao.findById(id);

        if (optionalDog.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        dogToUpdate.setId(id);
        dogToUpdate.setUser(optionalDog.get().getUser());      // proteggi proprietario
        dogToUpdate.setBreed(optionalDog.get().getBreed());

        dogDao.save(dogToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
