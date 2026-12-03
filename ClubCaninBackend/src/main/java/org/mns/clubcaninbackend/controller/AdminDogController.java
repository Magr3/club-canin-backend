package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dao.AcquiredSkillDao;
import org.mns.clubcaninbackend.dao.DogDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.dto.AdminDogDetail;
import org.mns.clubcaninbackend.dto.AdminDogItem;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Lista e dettaglio dei cani per l'admin.
 * Separato da DogController perché lì tutto è filtrato sul proprietario (l'admin non ha cani e prenderebbe 403).
 * Solo lettura.
 */
@RestController
@CrossOrigin
@IsAdmin
public class AdminDogController {

    protected DogDao dogDao;
    protected ReservationDao reservationDao;
    protected AcquiredSkillDao acquiredSkillDao;

    @Autowired
    public AdminDogController(DogDao dogDao, ReservationDao reservationDao,
                             AcquiredSkillDao acquiredSkillDao) {
        this.dogDao = dogDao;
        this.reservationDao = reservationDao;
        this.acquiredSkillDao = acquiredSkillDao;
    }

    /** Tutti i cani, con razza e proprietario caricati nella stessa query (niente N+1). */
    @GetMapping("/dog/list")
    public List<AdminDogItem> list() {
        return dogDao.findAllForAdmin().stream()
                .map(AdminDogItem::of)
                .toList();
    }

    /** Dettaglio di un cane: info, proprietario, storico corsi e competenze (3 query). 404 se non esiste. */
    @GetMapping("/dog/detail/{id}")
    public AdminDogDetail detail(@PathVariable int id) {
        Dog dog = dogDao.findByIdForAdmin(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return AdminDogDetail.of(
                dog,
                reservationDao.findByDogIdWithCourse(id),
                acquiredSkillDao.findByDogIdWithSkill(id));
    }
}
