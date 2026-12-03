package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.dao.AcquiredSkillDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.CoachStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

/**
 * Validazione di una competenza acquisita.
 * - admin: coach e data arrivano dal body (registra una validazione fatta da un altro).
 * - coach ACTIVE: solo per i cani che hanno partecipato a una sua séance; coach e data li mette il server.
 * - altri (soci, coach INACTIVE) -> 403.
 * Se la coppia (cane, skill) esiste già -> 409.
 */
@Service
public class AcquiredSkillService {

    private final AcquiredSkillDao acquiredSkillDao;
    private final ReservationDao reservationDao;

    public AcquiredSkillService(AcquiredSkillDao acquiredSkillDao, ReservationDao reservationDao) {
        this.acquiredSkillDao = acquiredSkillDao;
        this.reservationDao = reservationDao;
    }

    @Transactional
    public AcquiredSkill validate(AcquiredSkill toInsert, AppUser caller) {
        Integer dogId = toInsert.getDog().getId();
        Integer skillId = toInsert.getSkill().getId();

        if (Boolean.TRUE.equals(caller.getIsAdmin())) {
            // Admin: coach e data arrivano dal body, la data può essere nel passato ma non nel futuro.
            if (toInsert.getCoach() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Le coach validateur est requis.");
            }
            if (toInsert.getAcquisitionDate() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La date d'acquisition est requise.");
            }
            if (toInsert.getAcquisitionDate().isAfter(LocalDate.now())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La date d'acquisition ne peut pas être dans le futur.");
            }
        } else if (caller instanceof Coach coach) {
            if (coach.getStatus() != CoachStatus.ACTIVE) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
            if (!reservationDao.existsNonCancelledByDogAndCoach(dogId, coach.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
            // Il coach è quello del token, non quello del body.
            toInsert.setCoach(coach);
            // La data è oggi: prima arrivava dal frontend (data della séance) e falliva per le séance future.
            toInsert.setAcquisitionDate(LocalDate.now());
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        AcquiredSkill.Key key = new AcquiredSkill.Key(dogId, skillId);
        if (acquiredSkillDao.findById(key).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        toInsert.setId(key);
        return acquiredSkillDao.save(toInsert);
    }
}
