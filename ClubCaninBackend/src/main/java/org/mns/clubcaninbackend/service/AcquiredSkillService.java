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
 * La regola d'autorizzazione della <b>validazione di una competenza</b> (caso d'uso C5, ticket 20 —
 * decisione di dominio in ADR-0005: il feedback del coach <b>è</b> un {@code AcquiredSkill}, non un
 * commento libero). Tenuta fuori dal controller, come gli altri métier del dossier.
 *
 * <p><b>Chi può creare un {@code AcquiredSkill}</b> — <i>admin</i> OR <i>coach titolare</i>:
 * <ul>
 *   <li><b>admin</b>: percorso amministrativo invariato — il coach validatore <b>e</b> la data
 *       d'acquisizione sono quelli designati nel corpo (l'admin registra <i>chi</i> ha validato e
 *       <i>quando</i>, tipicamente a posteriori). Nessuna regressione.</li>
 *   <li><b>coach {@code ACTIVE}</b>: valida solo cani che ha <b>effettivamente istruito</b> (una
 *       prenotazione non annullata su una sua séance — {@link ReservationDao#existsNonCancelledByDogAndCoach}).
 *       Il {@code coach} dell'entità è imposto <b>dal token</b>, mai dal body (<b>anti-falsificazione
 *       del validatore</b>: un coach non attribuisce una validazione a un altro), e la
 *       {@code acquisitionDate} è imposta a <b>oggi</b> per la stessa ragione: è l'istante in cui
 *       l'attore agisce, non un dato che il client sceglie. Un coach {@code INACTIVE} è ritirato:
 *       non valida più (403).</li>
 *   <li><b>chiunque altro</b> (Membre) → 403.</li>
 * </ul>
 *
 * <p>Un solo punto crea l'{@code AcquiredSkill}: la coppia {@code (dogId, skillId)} già esistente →
 * <b>409</b> (invariato).
 */
@Service
public class AcquiredSkillService {

    private final AcquiredSkillDao acquiredSkillDao;
    private final ReservationDao reservationDao;

    public AcquiredSkillService(AcquiredSkillDao acquiredSkillDao, ReservationDao reservationDao) {
        this.acquiredSkillDao = acquiredSkillDao;
        this.reservationDao = reservationDao;
    }

    /**
     * Crea la validazione, applicando la regola «admin OR coach titolare» e impostando <b>coach e
     * data</b> dal server per un coach chiamante. {@code dog}/{@code skill} arrivano già validati dal
     * controller ({@code @Validated(OnCreate)}); {@code coach} e {@code acquisitionDate} del body sono
     * ignorati per un coach chiamante e obbligatori per un admin.
     *
     * @return l'entità salvata (coach = il validatore effettivo, data = quella effettiva di validazione)
     * @throws ResponseStatusException 403 (non autorizzato / partecipazione assente / coach INACTIVE),
     *                                 400 (admin senza coach designato, senza data, o con data futura),
     *                                 409 (coppia già esistente)
     */
    @Transactional
    public AcquiredSkill validate(AcquiredSkill toInsert, AppUser caller) {
        Integer dogId = toInsert.getDog().getId();
        Integer skillId = toInsert.getSkill().getId();

        if (Boolean.TRUE.equals(caller.getIsAdmin())) {
            // Percorso amministrativo: l'admin REGISTRA una validazione altrui, tipicamente a posteriori.
            // Coach validatore e data d'acquisizione sono entrambi dati del corpo — è il solo percorso in
            // cui una data passata ha senso (data entry storico). Con le annotazioni OnCreate rimosse
            // dall'entità, i due vincoli si applicano qui.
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
            // L'attore lo mette il server: coach dal token, il body è ignorato (anti-falsificazione).
            toInsert.setCoach(coach);
            // E con l'attore, l'ISTANTE: la competenza è acquisita quando il coach la valida, cioè ORA.
            // Il body è ignorato anche qui. Prima la data arrivava dal FE ed era quella della séance:
            // su una séance futura violava @PastOrPresent e il gesto falliva con 400 in modo sistematico.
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
