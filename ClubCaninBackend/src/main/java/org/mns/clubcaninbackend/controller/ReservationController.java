package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.validation.Valid;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.dto.BookingRequest;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.security.AppUserDetails;
import org.mns.clubcaninbackend.service.ReservationService;
import org.mns.clubcaninbackend.view.ReservationView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
public class ReservationController {

    protected ReservationDao reservationDao;
    private final ReservationService reservationService;

    @Autowired
    public ReservationController(ReservationDao reservationDao, ReservationService reservationService) {
        this.reservationDao = reservationDao;
        this.reservationService = reservationService;
    }

    /** Il Member autenticato. Un account non-Member (Coach/Admin) non prenota: 403. */
    private Member currentMember(AppUserDetails principal) {
        AppUser appUser = principal.getAppUser();
        if (!(appUser instanceof Member member)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return member;
    }

    @GetMapping("/reservation/list")
    @JsonView(ReservationView.class)
    public List<Reservation> getAllReservations() {
        return reservationDao.findAll();
    }

    /** Le sole prenotazioni del proprietario (dal token), tutti gli stati, con course e dog. */
    @GetMapping("/reservation")
    @JsonView(ReservationView.class)
    public List<Reservation> getMyReservations(@AuthenticationPrincipal AppUserDetails principal) {
        return reservationService.findOwnReservations(currentMember(principal));
    }

    /**
     * Il feed «prossime prenotazioni» del dashboard (07a): solo le proprie, future e CONFIRMED,
     * ordinate per data/ora. La {@code Detail} espone anche il coach del corso (firstName/lastName),
     * necessario alla card dashboard e assente dalla view base.
     */
    @GetMapping("/reservation/upcoming")
    @JsonView(ReservationView.Detail.class)
    public List<Reservation> getUpcomingReservations(@AuthenticationPrincipal AppUserDetails principal) {
        return reservationService.findUpcomingReservations(currentMember(principal));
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

    /**
     * Prenota un proprio cane a una seance. Proprietario dal token; corpo = seance + cane (id).
     * La regola di accettazione a 8 casi e nel componente metier {@link ReservationService}
     * ({@code BookingPolicy}): ogni rifiuto risponde con lo status e il messaggio specifici.
     */
    @PostMapping("/reservation")
    @JsonView(ReservationView.class)
    public ResponseEntity<Reservation> createReservation(@RequestBody @Valid BookingRequest request,
                                                         @AuthenticationPrincipal AppUserDetails principal) {
        Member requester = currentMember(principal);
        Reservation reservation = reservationService.book(request.courseId(), request.dogId(), requester);
        return new ResponseEntity<>(reservation, HttpStatus.CREATED);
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
