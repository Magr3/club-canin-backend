package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/**
 * Rifiuto di una regola del ciclo di vita del coach ({@link CoachLifecycleService}): porta lo status
 * HTTP e il messaggio da mostrare tale e quale all'utente. Mappata in risposta {@code {message}} dal
 * {@code CoachLifecycleExceptionHandler}. A differenza di {@code BookingRejectionReason} (messaggi
 * statici in enum) il messaggio e' passato al costruttore: il caso 409 vi interpola l'id del coach.
 */
public class CoachLifecycleException extends RuntimeException {

    private final HttpStatus status;

    public CoachLifecycleException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
