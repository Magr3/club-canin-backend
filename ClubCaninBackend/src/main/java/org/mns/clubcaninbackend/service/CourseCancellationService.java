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
 * Regola di dominio dell'annullamento di una seance: persiste la transizione di {@code courseStatus}
 * e, se e una vera <b>entrata in annullamento</b> (verso {@code CANCELLED} da uno stato diverso),
 * annulla <b>a cascata</b> tutte le prenotazioni {@code CONFIRMED} della seance invocando il verbo di
 * dominio {@link Reservation#cancel()} (soft-cancel, non DELETE fisica) — nella <b>stessa
 * transazione</b> del salvataggio. E' il <b>duale, lato seance</b>, del {@code MemberSuspensionService}
 * (15): la sospensione annulla le prenotazioni <i>di un membre</i>, qui l'annullamento della seance
 * annulla le prenotazioni <i>di un corso</i>.
 *
 * <p><b>Perche a cascata.</b> Una seance {@code CANCELLED} non si terra, ma le sue prenotazioni
 * {@code CONFIRMED} resterebbero appese: il socio si crede iscritto e il posto risulta occupato
 * ({@code freePlaces = maxParticipants - COUNT(CONFIRMED)}) su un corso morto. Annullare i posti alla
 * transizione rende {@code freePlaces}/{@code confirmedCount} corretti <b>senza toccare la logica di
 * conteggio</b> — l'invariante e vera in ogni lettura perche cambia lo <b>stato</b>, non la query.
 *
 * <p><b>Guardia sulla data (seance passata).</b> Annullare una seance <b>gia consumata</b> falsifica
 * il registro (la seance <i>si e tenuta</i>): la transizione a {@code CANCELLED} vi e rifiutata con
 * <b>409</b>. Il confine e la <b>data persistita</b> della seance (passata dal chiamante), <b>non</b>
 * la data del body: cosi un admin non puo lavare la storia di una seance passata riprogrammandola in
 * avanti nella stessa PUT di annullamento. {@code oggi} e incluso (ancora annullabile), coerente col
 * confine {@code date >= oggi} del 15/16. La cascata resta limitata alle seance non ancora consumate.
 *
 * <p><b>Idempotente e atomico.</b> La cascata scatta sulla <b>transizione</b>, non sullo stato finale:
 * un re-PUT su una seance <b>gia</b> {@code CANCELLED} ({@code previousStatus == CANCELLED}) non la
 * rilancia (le prenotazioni sono gia annullate → no-op, 0). Salvataggio e cascata commitano o
 * rollbackano insieme.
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
     * Applica la transizione: salva la {@code course} gia portata al nuovo stato e, se e una vera
     * <b>entrata in annullamento</b> ({@code previousStatus != CANCELLED} e nuovo stato
     * {@code CANCELLED}), annulla a cascata le sue prenotazioni {@code CONFIRMED}. Se la seance e gia
     * passata ({@code persistedDate < oggi}) la transizione a {@code CANCELLED} e rifiutata con
     * {@code 409} <b>prima</b> di persistere (stato non cambiato). Atomico: salvataggio e cascata
     * commitano o rollbackano insieme.
     *
     * @param previousStatus lo stato letto dal record DB prima della sovrascrittura (per rilevare la
     *                       transizione, non lo stato finale).
     * @param persistedDate  la data <b>persistita</b> della seance (dal record DB), autorevole per il
     *                       «gia passata»: non la data del body, che l'admin potrebbe aver spostato in
     *                       avanti nella stessa richiesta di annullamento.
     * @return il numero di prenotazioni annullate da questa transizione; {@code 0} quando la cascata
     *         non scatta (update che non annulla, re-PUT su gia {@code CANCELLED}), cosi il chiamante
     *         puo dire all'admin quanti soci ha colpito.
     */
    @Transactional
    public int applyStatusTransition(Course course, CourseStatus previousStatus, LocalDate persistedDate) {
        boolean entersCancellation = previousStatus != CourseStatus.CANCELLED
                && course.getCourseStatus() == CourseStatus.CANCELLED;

        // Guardia PRIMA del save (a differenza del MemberSuspensionService, che salva poi valuta): il
        // 409 su seance passata deve lasciare lo stato invariato, quindi si rifiuta senza persistere.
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
