package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/**
 * I motivi di rifiuto della messaggistica (stile {@link BookingRejectionReason}: status HTTP +
 * messaggio FR mostrato tale e quale). Entrambi 403.
 *
 * <p><b>Anti-IDOR:</b> {@code RECIPIENT_NOT_ALLOWED} e' volutamente <b>unico</b> per Membre↔Membre,
 * membre→admin non canonico, self e destinatario inesistente: non rivela quale dei casi si e'
 * verificato (ne' l'esistenza del 2° admin o di un utente).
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
