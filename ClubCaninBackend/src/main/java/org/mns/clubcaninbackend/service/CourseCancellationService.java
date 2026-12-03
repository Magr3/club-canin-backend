package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.Reservation;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Annullamento di una séance: salva lo stato e, se passa a CANCELLED, annulla anche tutte le prenotazioni
 * CONFIRMED, nella stessa transazione. Così i posti liberi restano corretti senza cambiare le query di conteggio.
 * Una séance già passata non si può annullare (409): si guarda la data salvata nel DB, non quella del body.
 * Se la séance era già CANCELLED non rifà niente.
 */
@Service
public class CourseCancellationService {

    private final CourseDao courseDao;
    private final ReservationDao reservationDao;

    public CourseCancellationService(CourseDao courseDao, ReservationDao reservationDao) {
        this.courseDao = courseDao;
        this.reservationDao = reservationDao;
    }

    /**
     * @param previousStatus stato nel DB prima della modifica
     * @param persistedDate data salvata nel DB (non quella del body)
     * @return numero di prenotazioni annullate (0 se nessuna)
     */
    @Transactional
    public int applyStatusTransition(Course course, CourseStatus previousStatus, LocalDate persistedDate) {
        boolean entersCancellation = previousStatus != CourseStatus.CANCELLED
                && course.getCourseStatus() == CourseStatus.CANCELLED;

        // Controllo prima del save: con il 409 lo stato non deve cambiare.
        if (entersCancellation && persistedDate.isBefore(LocalDate.now())) {
            throw new CourseCancellationException(HttpStatus.CONFLICT,
                    "Annulation impossible : la séance #" + course.getId() + " est déjà passée.");
        }

        courseDao.save(course);

        if (!entersCancellation) {
            return 0;
        }

        List<Reservation> toCancel = reservationDao.findConfirmedByCourse(course.getId());
        toCancel.forEach(Reservation::cancel);
        reservationDao.saveAll(toCancel);
        return toCancel.size();
    }
}
