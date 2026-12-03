package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/** Errore sulle regole del coach (stato + messaggio). Il messaggio è passato al costruttore perché contiene l'id del coach. */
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
