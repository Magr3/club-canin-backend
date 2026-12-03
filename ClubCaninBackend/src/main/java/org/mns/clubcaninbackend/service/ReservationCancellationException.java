package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/**
 * Errore 409: non si può annullare una prenotazione su una séance già passata.
 * Altrimenti un socio potrebbe far sparire una partecipazione reale dallo storico del cane.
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
