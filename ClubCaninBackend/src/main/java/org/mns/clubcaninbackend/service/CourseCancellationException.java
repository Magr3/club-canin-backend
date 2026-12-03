package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/** Errore quando si annulla una séance già passata (409). */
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
