package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.dao.AcquiredSkillDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.DogDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.model.ReservationStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Orchestrazione della prenotazione: carica i dati (corso sotto lock), delega la decisione a
 * otto casi al {@link BookingPolicy} (componente metier puro), e persiste la prenotazione
 * CONFIRMED. Il proprietario arriva sempre dal JWT, mai dal body (anti-IDOR).
 *
 * <p><b>Controllo posti e insert in un'unica transazione con lock pessimistico</b> sul corso
 * (SELECT ... FOR UPDATE), non count-then-insert: la contesa e concentrata su un'unica riga
 * "calda" (la seance quasi piena) e la sezione critica e brevissima — serializzare quel tratto
 * elimina l'overbooking a costo trascurabile, mentre l'ottimistico degraderebbe in
 * conflitti/retry proprio sull'ultimo posto conteso, la UX peggiore.
 */
@Service
public class ReservationService {

    private final CourseDao courseDao;
    private final DogDao dogDao;
    private final ReservationDao reservationDao;
    private final AcquiredSkillDao acquiredSkillDao;
    private final BookingPolicy bookingPolicy;

    public ReservationService(CourseDao courseDao, DogDao dogDao, ReservationDao reservationDao,
                              AcquiredSkillDao acquiredSkillDao, BookingPolicy bookingPolicy) {
        this.courseDao = courseDao;
        this.dogDao = dogDao;
        this.reservationDao = reservationDao;
        this.acquiredSkillDao = acquiredSkillDao;
        this.bookingPolicy = bookingPolicy;
    }

    /**
     * Prenota {@code dogId} alla seance {@code courseId} per conto di {@code requester}.
     *
     * @return la {@link Reservation} creata (CONFIRMED)
     * @throws BookingException        se uno degli 8 casi di rifiuto si applica
     * @throws ResponseStatusException 404 se la seance non esiste
     */
    @Transactional
    public Reservation book(Integer courseId, Integer dogId, Member requester) {
        // Lock pessimistico sul corso: apre la sezione critica conteggio-posti + insert.
        Course course = courseDao.findByIdForUpdate(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Séance introuvable."));

        // Un id di cane inesistente e trattato come "non tuo" (403): non si rivela l'esistenza (anti-IDOR).
        Dog dog = dogDao.findById(dogId)
                .orElseThrow(() -> new BookingException(BookingRejectionReason.DOG_NOT_OWNED));

        // Duplicato = stesso cane gia CONFIRMED (spec 05a). Una chiave CANCELLED non e un duplicato:
        // ri-prenotare dopo un annullamento (ticket 06) e lecito e ri-porta la riga a CONFIRMED.
        Reservation.Key key = new Reservation.Key(courseId, dogId);
        boolean alreadyConfirmed = reservationDao.findById(key)
                .map(existing -> existing.getReservationStatus() == ReservationStatus.CONFIRMED)
                .orElse(false);
        long confirmedCount = reservationDao.countByCourseAndStatus(courseId, ReservationStatus.CONFIRMED);
        Set<Integer> dogSkillIds = acquiredSkillDao.findSkillIdsByDog(dogId);

        bookingPolicy.evaluate(course, dog, requester, confirmedCount, alreadyConfirmed,
                        dogSkillIds, LocalDate.now())
                .ifPresent(reason -> { throw new BookingException(reason); });

        Reservation reservation = new Reservation();
        reservation.setId(key);
        reservation.setCourse(course);
        reservation.setDog(dog);
        reservation.setReservationStatus(ReservationStatus.CONFIRMED);
        reservation.setMadeAt(LocalDateTime.now());
        return reservationDao.save(reservation);
    }

    /** Le prenotazioni del proprietario (dal token), tutti gli stati, per recap/dashboard. */
    @Transactional(readOnly = true)
    public List<Reservation> findOwnReservations(Member requester) {
        return reservationDao.findByOwner(requester.getId());
    }

    /**
     * Legge una singola prenotazione, solo se appartiene al {@code requester} (anti-IDOR): la
     * prenotazione appartiene al proprietario del cane, mai dedotto dal path.
     *
     * @throws ResponseStatusException 404 se la prenotazione non esiste;
     *                                 403 se non appartiene al {@code requester}
     */
    @Transactional(readOnly = true)
    public Reservation findOwnReservation(Integer courseId, Integer dogId, Member requester) {
        return loadOwnReservation(courseId, dogId, requester);
    }

    /**
     * Annulla una propria prenotazione (verbo di dominio: transizione a CANCELLED, non DELETE
     * fisica). Il posto si libera perche i posti occupati contano solo le CONFIRMED. Idempotente:
     * annullare una gia CANCELLED e un no-op.
     *
     * <p><b>Guardia: non si annulla una prenotazione su una seance gia passata</b> (ticket 50). E la
     * stessa regola del <b>30</b> dal lato socio — <i>annullare cio che si e gia consumato falsifica il
     * registro</i> — con lo stesso status (409) e lo stesso confine ({@code course.date >= oggi}). Senza,
     * il socio poteva portare a CANCELLED la prenotazione di una seance <b>realmente frequentata</b>, e il
     * conteggio {@code coursSuivis} della fiche chien (37j, che distingue di proposito partecipazione da
     * disdetta) scendeva di uno su un dato non ambiguo ma <b>falso</b>.
     *
     * <p>L'ordine delle verifiche non e indifferente: 404/403 <b>prima</b> della guardia temporale. Una
     * prenotazione altrui resta 403 e non 409, perche il 409 rivelerebbe che esiste e che e passata —
     * l'anti-IDOR del 03/05a non si allenta per un messaggio d'errore piu preciso.
     *
     * @throws ResponseStatusException             404 se la prenotazione non esiste;
     *                                             403 se non appartiene al {@code requester} (anti-IDOR)
     * @throws ReservationCancellationException     409 se la seance e gia passata
     */
    @Transactional
    public void cancel(Integer courseId, Integer dogId, Member requester) {
        Reservation reservation = loadOwnReservation(courseId, dogId, requester);

        if (reservation.getCourse().getDate().isBefore(LocalDate.now())) {
            throw new ReservationCancellationException(HttpStatus.CONFLICT,
                    "Annulation impossible : la séance du "
                            + reservation.getCourse().getDate() + " est déjà passée.");
        }

        reservation.cancel();
        reservationDao.save(reservation);
    }

    /**
     * Carica una prenotazione applicando l'anti-IDOR in un solo punto: la prenotazione appartiene
     * al proprietario del cane (dal token), mai dedotto dal path.
     *
     * @throws ResponseStatusException 404 se la prenotazione non esiste;
     *                                 403 se non appartiene al {@code requester}
     */
    private Reservation loadOwnReservation(Integer courseId, Integer dogId, Member requester) {
        Reservation.Key key = new Reservation.Key(courseId, dogId);
        Reservation reservation = reservationDao.findById(key)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Réservation introuvable."));

        if (!reservation.getDog().isOwnedBy(requester)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return reservation;
    }

    /**
     * Il feed «prossime prenotazioni» del dashboard (07a): solo le proprie, future e CONFIRMED,
     * ordinate per data/ora. «Oggi» dal server (mai dal client) per definire il confine future.
     */
    @Transactional(readOnly = true)
    public List<Reservation> findUpcomingReservations(Member requester) {
        return reservationDao.findUpcomingByOwner(requester.getId(), LocalDate.now());
    }
}
