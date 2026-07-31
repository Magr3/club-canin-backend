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
 * Lettura dei <b>cani del club per l'admin</b> (ticket 33): lista (maquette {@code 11_chiens_liste})
 * e fiche ({@code 11b_chien_fiche_detail}). Superficie <b>separata</b> da {@link DogController}, che
 * è owner-scoped per costruzione ({@code owner} dal JWT, 403 su cane altrui): l'admin non è un
 * {@code Member}, non possiede cani, e lì riceverebbe 403 su ogni lettura. Qui l'admin li vede
 * <b>tutti</b>, per la <b>gestione amministrativa del club</b> (nessuno scoping owner). Lo scoping
 * del socio resta intatto: questa classe non lo tocca.
 *
 * <p><b>Scelta di rotte</b> — controller dedicato con {@code @IsAdmin} a livello di classe (come
 * {@code CoachController}) e path {@code /dog/list} + {@code /dog/detail/{id}}: match esatti /
 * segmento aggiuntivo che <b>non collidono</b> con {@code GET /dog} / {@code GET /dog/{id}} del socio.
 *
 * <p><b>Sola lettura</b>: modifica e cancellazione cani dall'admin sono fuori scope (la cancellazione
 * RGPD è l'axe D6). Il punto RGPD della projection è documentato su {@link AdminDogItem} /
 * {@link AdminDogDetail} (finalità dichiarata, minimizzazione).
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

    /**
     * La lista di <b>tutti</b> i cani ({@link AdminDogItem}), da una sola query con {@code breed} +
     * {@code owner} già caricati (no N+1). Nessuno scoping owner: l'admin vede tutto il club.
     */
    @GetMapping("/dog/list")
    public List<AdminDogItem> list() {
        return dogDao.findAllForAdmin().stream()
                .map(AdminDogItem::of)
                .toList();
    }

    /**
     * La fiche di un cane ({@link AdminDogDetail}): informations + proprietario (con recapiti),
     * historique des cours e competenze acquisite, ciascuno da una query mirata (tre in tutto, no
     * N+1). Cane inesistente → <b>404</b>. Nessun 403 owner-based: l'admin vede tutti i cani.
     */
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
