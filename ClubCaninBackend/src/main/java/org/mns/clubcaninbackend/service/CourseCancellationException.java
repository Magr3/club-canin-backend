package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/**
 * Rifiuto della regola di annullamento a cascata di una seance ({@link CourseCancellationService}):
 * porta lo status HTTP e il messaggio da mostrare tale e quale all'utente. Mappato in risposta
 * {@code {message}} dal {@code CourseCancellationExceptionHandler}, stesso stile del duale
 * {@code CoachLifecycleException}. Caso 409: annullare una seance <b>gia passata</b>
 * ({@code course.date < oggi}) falsifica il registro — la seance <i>si e tenuta</i> — e diverge dal
 * confine {@code course.date >= oggi} della cascata di sospensione (15/16): la transizione a
 * {@code CANCELLED} vi e rifiutata. Il messaggio e passato al costruttore (vi si interpola l'id).
 */
public class CourseCancellationException extends RuntimeException {

    private final HttpStatus status;

    public CourseCancellationException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
