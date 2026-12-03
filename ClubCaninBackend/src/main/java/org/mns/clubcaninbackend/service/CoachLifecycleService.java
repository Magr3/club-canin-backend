package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.CoachStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Regole sullo stato dei coach:
 * - un coach può passare a INACTIVE solo se non ha séance da oggi in poi (altrimenti 409);
 * - un coach INACTIVE non può ricevere nuove séance (422).
 * Un coach INACTIVE può comunque fare login e usare la messaggistica.
 */
@Service
public class CoachLifecycleService {

    private final CoachDao coachDao;
    private final CourseDao courseDao;

    public CoachLifecycleService(CoachDao coachDao, CourseDao courseDao) {
        this.coachDao = coachDao;
        this.courseDao = courseDao;
    }

    /**
     * Salva il nuovo stato. Se è una disattivazione (ACTIVE -> INACTIVE) e il coach ha séance future -> 409.
     * Gli altri casi (riattivazione, INACTIVE -> INACTIVE) salvano e basta.
     */
    @Transactional
    public void applyStatusTransition(Coach coach, CoachStatus previousStatus) {
        boolean deactivating = previousStatus == CoachStatus.ACTIVE
                && coach.getStatus() == CoachStatus.INACTIVE;
        if (deactivating && courseDao.existsUpcomingByCoach(coach.getId(), LocalDate.now())) {
            throw new CoachLifecycleException(HttpStatus.CONFLICT,
                    "Désactivation impossible : le coach #" + coach.getId() + " a des séances à venir.");
        }
        coachDao.save(coach);
    }

    /**
     * 422 se il coach è INACTIVE. Se l'id è null o il coach non esiste non fa niente:
     * ci pensano la validazione e il vincolo FK.
     */
    public void assertAssignable(Integer coachId) {
        if (coachId == null) {
            return;
        }
        coachDao.findById(coachId)
                .filter(coach -> coach.getStatus() == CoachStatus.INACTIVE)
                .ifPresent(coach -> {
                    throw new CoachLifecycleException(HttpStatus.UNPROCESSABLE_ENTITY,
                            "Coach désactivé : non assignable à une nouvelle séance.");
                });
    }
}
