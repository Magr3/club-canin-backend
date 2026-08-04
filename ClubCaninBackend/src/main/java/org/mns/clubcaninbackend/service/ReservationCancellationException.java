package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/**
 * Rifiuto della regola di annullamento di una <b>prenotazione</b> ({@link ReservationService#cancel}):
 * porta lo status HTTP e il messaggio da mostrare tale e quale all'utente. Mappato in risposta
 * {@code {message}} dal {@code ReservationCancellationExceptionHandler}, stesso stile di
 * {@code CourseCancellationException} / {@code CoachLifecycleException} / {@code CourseCapacityException}.
 *
 * <p><b>Caso 409: la seance e gia passata</b> ({@code course.date < oggi}). E la <b>stessa regola del
 * ticket 30</b> — <i>annullare cio che si e gia consumato falsifica il registro</i> — vista dal lato
 * <b>socio</b> invece che dal lato admin: la 30 rifiuta all'admin di annullare una <i>seance</i> passata,
 * questa rifiuta al socio di annullare la propria <i>prenotazione</i> su una seance passata. Stesso
 * status e stesso confine ({@code course.date >= oggi}, coerente anche con la cascata di sospensione
 * 15/16), perche e la stessa affermazione: la seance <i>si e tenuta</i>.
 *
 * <p><b>Perche non e una regola cosmetica.</b> Il progetto distingue di proposito <i>partecipazione</i> da
 * <i>disdetta</i> (criterio del 37j, reso visibile nella fiche chien). Senza questa guardia il socio poteva
 * portare a {@code CANCELLED} una prenotazione su una seance realmente frequentata, e con essa far scendere
 * il conteggio {@code coursSuivis} del cane: il dato non diventava ambiguo, diventava <b>falso</b>.
 *
 * <p><b>Perche non si controlla anche {@code courseStatus}</b>: su una seance {@code CANCELLED} la cascata
 * del 30 ha gia portato a {@code CANCELLED} le prenotazioni confermate, quindi non c'e nulla da annullare.
 * L'invariante vive li, e duplicarlo qui lo renderebbe due volte vero e una volta manutenibile.
 */
public class ReservationCancellationException extends RuntimeException {

    private final HttpStatus status;

    public ReservationCancellationException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
