package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.dto.AdminReservationItem;
import org.mns.clubcaninbackend.model.ReservationStatus;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Lettura delle <b>prenotazioni del club per l'admin</b> (ticket 35, maquette
 * {@code 07_reservations_liste}). Superficie <b>separata</b> da {@link ReservationController}, che è
 * owner-scoped per costruzione (proprietario dal JWT): l'admin non è un {@code Member}, non possiede
 * prenotazioni, e lì riceverebbe 403. Qui le vede <b>tutte</b>, per la <b>gestione amministrativa del
 * club</b> (nessuno scoping owner). Gli endpoint owner-scoped restano intatti: questa classe non li
 * tocca.
 *
 * <p><b>Ricostruzione legittima, non ripristino.</b> Il vecchio {@code GET /reservation/list} è stato
 * <b>rimosso</b> nell'hardening 02 perché apriva un {@code findAll()} dell'entità {@code Reservation}
 * a <b>qualunque</b> loggato (autorizzazione assente + over-exposure). Questo endpoint riusa il
 * <b>path</b> di proposito — la coincidenza è il punto: è la <b>stessa risorsa con una superficie
 * diversa</b>, ora {@code @IsAdmin} + {@link AdminReservationItem} (mai l'entità nuda). La rimozione
 * era corretta per <b>quel</b> endpoint; questo soddisfa lo stesso bisogno senza i due difetti.
 *
 * <p><b>Scelta di rotta</b> — controller dedicato con {@code @IsAdmin} a livello di classe (come
 * {@link AdminDogController}), a tenere la superficie admin separata da quella del socio.
 */
@RestController
@CrossOrigin
@IsAdmin
public class AdminReservationController {

    protected ReservationDao reservationDao;

    @Autowired
    public AdminReservationController(ReservationDao reservationDao) {
        this.reservationDao = reservationDao;
    }

    /**
     * La lista prenotazioni ({@link AdminReservationItem}), da una sola query con cane + proprietario
     * + séance + tipo già caricati (no N+1). I tre filtri sono opzionali e combinabili:
     * {@code ?courseId} (prenotazioni di una séance), {@code ?memberId} (prenotazioni di un socio),
     * {@code ?status=CONFIRMED|CANCELLED} (stato reale). «À venir»/«Terminées» sono derivati dalla
     * data lato FE; «En attente» non esiste nel dominio.
     */
    @GetMapping("/reservation/list")
    public List<AdminReservationItem> list(@RequestParam(required = false) Integer courseId,
                                           @RequestParam(required = false) Integer memberId,
                                           @RequestParam(required = false) ReservationStatus status) {
        return reservationDao.findForAdmin(courseId, memberId, status).stream()
                .map(AdminReservationItem::of)
                .toList();
    }
}
