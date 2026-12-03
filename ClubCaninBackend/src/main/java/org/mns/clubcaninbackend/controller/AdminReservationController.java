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
 * Lista delle prenotazioni per l'admin, separata da ReservationController che è filtrato sul proprietario.
 * Restituisce un DTO e non l'entità Reservation.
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

    /** Filtri opzionali e combinabili: courseId, memberId, status. Una sola query con fetch (niente N+1). */
    @GetMapping("/reservation/list")
    public List<AdminReservationItem> list(@RequestParam(required = false) Integer courseId,
                                           @RequestParam(required = false) Integer memberId,
                                           @RequestParam(required = false) ReservationStatus status) {
        return reservationDao.findForAdmin(courseId, memberId, status).stream()
                .map(AdminReservationItem::of)
                .toList();
    }
}
