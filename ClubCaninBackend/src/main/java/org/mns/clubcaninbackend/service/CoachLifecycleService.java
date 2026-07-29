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
 * Le due regole di dominio del ciclo di vita del coach, tenute fuori dai controller (stesso principio
 * del {@code MemberSuspensionService} del 15):
 *
 * <ol>
 *   <li><b>Transizione di stato</b> ({@link #applyStatusTransition}). Un coach ritirato passa a
 *       {@code INACTIVE}, ma solo se non ha <b>seance a venir</b> ({@code course.date >= oggi}, oggi
 *       incluso): altrimenti <b>409</b> — prima si riassegnano quelle seance. Le seance passate
 *       mantengono il riferimento al coach (storico intatto). Idempotente su {@code INACTIVE ->
 *       INACTIVE}; la riattivazione {@code INACTIVE -> ACTIVE} e' sempre consentita, senza effetti
 *       collaterali.</li>
 *   <li><b>Guardia di assegnabilita'</b> ({@link #assertAssignable}). Un coach {@code INACTIVE} non
 *       e' assegnabile a una <b>nuova</b> seance: <b>422</b>. E' un invariante server-side (al seam
 *       di {@code POST}/{@code PUT} course), non una cortesia di UI.</li>
 * </ol>
 *
 * <p>{@code INACTIVE} tocca solo le <b>risorse del club</b> (le seance): il coach continua ad
 * autenticarsi e a usare la messaggeria — nessun override di {@code isBanned()}, {@code INACTIVE !=
 * BANNED}. E' l'analogo del membre {@code SUSPENDED}, non del {@code BANNED}.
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
     * Applica la transizione al coach gia' portato al nuovo stato. Se e' una vera <b>disattivazione</b>
     * ({@code previousStatus == ACTIVE} e nuovo stato {@code INACTIVE}) e il coach ha almeno una
     * seance non ancora consumata → {@code 409}, stato non cambiato. Altrimenti persiste. La guardia
     * scatta sulla <b>transizione</b>, non sullo stato finale: un secondo PUT {@code INACTIVE} su un
     * gia'-{@code INACTIVE} ({@code previousStatus != ACTIVE}) e' un no-op idempotente (nessuna query,
     * salva e basta); la riattivazione {@code -> ACTIVE} non entra nella guardia.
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
     * Rifiuta l'assegnazione di una seance a un coach {@code INACTIVE} ({@code 422}). Carica il coach
     * di destinazione dal DB (il body dell'assegnazione porta solo l'id, non lo stato). Se l'id e'
     * nullo o il coach non esiste non fa nulla: la validazione {@code @NotNull} e l'eventuale
     * violazione di FK restano competenza dei loro handler.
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
