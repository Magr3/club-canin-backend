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
 * Prenotazione: carica i dati, chiede a BookingPolicy se è accettata e salva la prenotazione CONFIRMED.
 * Il proprietario viene sempre dal JWT.
 * Per evitare l'overbooking leggo il corso con un lock pessimistico (SELECT ... FOR UPDATE):
 * due prenotazioni sulla stessa séance vengono eseguite una dopo l'altra.
 * Ho scelto il pessimistico perché la contesa è su una sola riga e dura poco;
 * con l'ottimistico l'ultimo posto darebbe errori e retry proprio quando c'è più gente.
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
     * @throws BookingException se la prenotazione è rifiutata
     * @throws ResponseStatusException 404 se la séance non esiste
     */
    @Transactional
    public Reservation book(Integer courseId, Integer dogId, Member requester) {
        // Da qui il corso è bloccato fino alla fine della transazione.
        Course course = courseDao.findByIdForUpdate(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Séance introuvable."));

        // Cane inesistente = 403 come un cane di un altro, per non rivelare se esiste.
        Dog dog = dogDao.findById(dogId)
                .orElseThrow(() -> new BookingException(BookingRejectionReason.DOG_NOT_OWNED));

        // Una prenotazione CANCELLED non è un duplicato: si può riprenotare e la riga torna CONFIRMED.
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

    @Transactional(readOnly = true)
    public List<Reservation> findOwnReservations(Member requester) {
        return reservationDao.findByOwner(requester.getId());
    }

    /** @throws ResponseStatusException 404 se non esiste, 403 se non è del socio */
    @Transactional(readOnly = true)
    public Reservation findOwnReservation(Integer courseId, Integer dogId, Member requester) {
        return loadOwnReservation(courseId, dogId, requester);
    }

    /**
     * Annulla una prenotazione (passa a CANCELLED). Se è già annullata non fa niente.
     * Non si può annullare su una séance passata (409).
     * Prima controllo 404/403 e poi la data: per una prenotazione di un altro deve uscire 403, non 409.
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

    /** Carica una prenotazione e controlla che sia del socio (anti-IDOR). */
    private Reservation loadOwnReservation(Integer courseId, Integer dogId, Member requester) {
        Reservation.Key key = new Reservation.Key(courseId, dogId);
        Reservation reservation = reservationDao.findById(key)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Réservation introuvable."));

        if (!reservation.getDog().isOwnedBy(requester)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return reservation;
    }

    /** Prossime prenotazioni CONFIRMED del socio. La data di oggi la prende il server. */
    @Transactional(readOnly = true)
    public List<Reservation> findUpcomingReservations(Member requester) {
        return reservationDao.findUpcomingByOwner(requester.getId(), LocalDate.now());
    }
}
