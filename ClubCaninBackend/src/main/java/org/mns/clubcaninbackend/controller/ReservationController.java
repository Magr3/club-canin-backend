package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.view.ReservationView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
public class ReservationController {

    protected ReservationDao reservationDao;

    @Autowired
    public ReservationController(ReservationDao reservationDao) {
        this.reservationDao = reservationDao;
    }

    @GetMapping("/reservation/list")
    @JsonView(ReservationView.class)
    public List<Reservation> getAllReservations() {
        return reservationDao.findAll();
    }

    @GetMapping("/reservation/{courseId}/{dogId}")
    @JsonView(ReservationView.Detail.class)
    public ResponseEntity<Reservation> getReservation(@PathVariable int courseId, @PathVariable int dogId) {
        Reservation.Key key = new Reservation.Key(courseId, dogId);
        Optional<Reservation> optionalReservation = reservationDao.findById(key);

        if (optionalReservation.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return new ResponseEntity<>(optionalReservation.get(), HttpStatus.OK);
    }

    @PostMapping("/reservation")
    @JsonView(ReservationView.Detail.class)
    public ResponseEntity<Reservation> createReservation(@RequestBody @Validated(Reservation.OnCreate.class) Reservation reservationToInsert) {
        Reservation.Key key = new Reservation.Key(
                reservationToInsert.getCourse().getId(),
                reservationToInsert.getDog().getId()
        );

        if (reservationDao.findById(key).isPresent()) {
            return new ResponseEntity<>(HttpStatus.CONFLICT);
        }

        reservationToInsert.setId(key);
        reservationDao.save(reservationToInsert);
        return new ResponseEntity<>(reservationToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/reservation/{courseId}/{dogId}")
    public ResponseEntity<Void> deleteReservation(@PathVariable int courseId, @PathVariable int dogId) {
        Reservation.Key key = new Reservation.Key(courseId, dogId);
        Optional<Reservation> optionalReservation = reservationDao.findById(key);

        if (optionalReservation.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        reservationDao.deleteById(key);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/reservation/{courseId}/{dogId}")
    public ResponseEntity<Void> updateReservation(@PathVariable int courseId, @PathVariable int dogId, @RequestBody @Validated(Reservation.OnUpdate.class) Reservation reservationToUpdate) {
        Reservation.Key key = new Reservation.Key(courseId, dogId);
        Optional<Reservation> optionalReservation = reservationDao.findById(key);

        if (optionalReservation.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        reservationToUpdate.setId(key);
        reservationToUpdate.setCourse(optionalReservation.get().getCourse());
        reservationToUpdate.setDog(optionalReservation.get().getDog());
        reservationToUpdate.setMadeAt(optionalReservation.get().getMadeAt());

        reservationDao.save(reservationToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
