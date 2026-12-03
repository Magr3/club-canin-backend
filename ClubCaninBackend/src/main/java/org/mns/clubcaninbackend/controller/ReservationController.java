package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.validation.Valid;
import org.mns.clubcaninbackend.dto.BookingRequest;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.security.AppUserDetails;
import org.mns.clubcaninbackend.security.IsActiveMember;
import org.mns.clubcaninbackend.service.ReservationService;
import org.mns.clubcaninbackend.view.ReservationView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@CrossOrigin
public class ReservationController {

    private final ReservationService reservationService;

    @Autowired
    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    /** Socio loggato. Coach e admin non prenotano -> 403. */
    private Member currentMember(AppUserDetails principal) {
        AppUser appUser = principal.getAppUser();
        if (!(appUser instanceof Member member)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return member;
    }

    /** Tutte le prenotazioni del socio loggato. */
    @GetMapping("/reservation")
    @JsonView(ReservationView.class)
    public List<Reservation> getMyReservations(@AuthenticationPrincipal AppUserDetails principal) {
        return reservationService.findOwnReservations(currentMember(principal));
    }

    /** Prossime prenotazioni CONFIRMED del socio, per la dashboard. La vista Detail include anche il nome del coach. */
    @GetMapping("/reservation/upcoming")
    @JsonView(ReservationView.Detail.class)
    public List<Reservation> getUpcomingReservations(@AuthenticationPrincipal AppUserDetails principal) {
        return reservationService.findUpcomingReservations(currentMember(principal));
    }

    /** Una prenotazione: 403 se non è del socio loggato, 404 se non esiste. */
    @GetMapping("/reservation/{courseId}/{dogId}")
    @JsonView(ReservationView.Detail.class)
    public Reservation getReservation(@PathVariable int courseId, @PathVariable int dogId,
                                      @AuthenticationPrincipal AppUserDetails principal) {
        return reservationService.findOwnReservation(courseId, dogId, currentMember(principal));
    }

    /** Prenota una séance per un proprio cane. Le regole di accettazione sono in ReservationService / BookingPolicy. */
    @PostMapping("/reservation")
    @JsonView(ReservationView.class)
    public ResponseEntity<Reservation> createReservation(@RequestBody @Valid BookingRequest request,
                                                         @AuthenticationPrincipal AppUserDetails principal) {
        Member requester = currentMember(principal);
        Reservation reservation = reservationService.book(request.courseId(), request.dogId(), requester);
        return new ResponseEntity<>(reservation, HttpStatus.CREATED);
    }

    /**
     * Annulla una prenotazione: passa a CANCELLED, la riga non si cancella.
     * 403 se non è del socio, 404 se non esiste. Se è già annullata non fa niente (204).
     * Un socio sospeso non può annullare: le sue prenotazioni sono già state annullate alla sospensione.
     */
    @PostMapping("/reservation/{courseId}/{dogId}/cancel")
    @IsActiveMember
    public ResponseEntity<Void> cancelReservation(@PathVariable int courseId, @PathVariable int dogId,
                                                  @AuthenticationPrincipal AppUserDetails principal) {
        reservationService.cancel(courseId, dogId, currentMember(principal));
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
