package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/**
 * Errore 422: maxParticipants non può scendere sotto le prenotazioni già confermate.
 * Nessuna prenotazione confermata viene tolta per far posto.
 */
public class CourseCapacityException extends RuntimeException {

    private final HttpStatus status;

    public CourseCapacityException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
