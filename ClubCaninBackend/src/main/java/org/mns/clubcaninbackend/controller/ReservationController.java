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

    /** Il Member autenticato. Un account non-Member (Coach/Admin) non prenota: 403. */
    private Member currentMember(AppUserDetails principal) {
        AppUser appUser = principal.getAppUser();
        if (!(appUser instanceof Member member)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return member;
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

    /**
     * Legge una singola prenotazione: consentita solo al proprietario (dal token). Anti-IDOR:
     * 403 se non e del chiamante, 404 se non esiste.
     */
    @GetMapping("/reservation/{courseId}/{dogId}")
    @JsonView(ReservationView.Detail.class)
    public Reservation getReservation(@PathVariable int courseId, @PathVariable int dogId,
                                      @AuthenticationPrincipal AppUserDetails principal) {
        return reservationService.findOwnReservation(courseId, dogId, currentMember(principal));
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

    /**
     * Annulla una propria prenotazione: transizione a {@code CANCELLED} (verbo di dominio, non
     * DELETE fisica — la riga resta come traccia del fatto). Proprietario dal token (anti-IDOR):
     * 403 se la prenotazione non e del chiamante, 404 se non esiste. Idempotente (no-op 204 su
     * una gia annullata). Annullare libera un posto (i posti occupati contano solo le CONFIRMED).
     * Scrittura di gestione: gateata da {@code @IsActiveMember} (un suspendu non annulla — la cascata
     * del ticket 15 gli ha gia liberato le prenotazioni non consumate alla sospensione).
     */
    @PostMapping("/reservation/{courseId}/{dogId}/cancel")
    @IsActiveMember
    public ResponseEntity<Void> cancelReservation(@PathVariable int courseId, @PathVariable int dogId,
                                                  @AuthenticationPrincipal AppUserDetails principal) {
        reservationService.cancel(courseId, dogId, currentMember(principal));
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
