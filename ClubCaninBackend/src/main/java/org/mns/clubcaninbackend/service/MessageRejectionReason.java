package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/**
 * Motivi di rifiuto della messaggistica (tutti 403).
 * RECIPIENT_NOT_ALLOWED è lo stesso per tutti i casi, così non si capisce se un utente esiste.
 */
public enum MessageRejectionReason {

    NOT_A_PARTICIPANT(HttpStatus.FORBIDDEN,
            "Vous n'avez pas accès à cette conversation."),
    RECIPIENT_NOT_ALLOWED(HttpStatus.FORBIDDEN,
            "Vous ne pouvez pas contacter ce destinataire.");

    private final HttpStatus status;
    private final String message;

    MessageRejectionReason(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
