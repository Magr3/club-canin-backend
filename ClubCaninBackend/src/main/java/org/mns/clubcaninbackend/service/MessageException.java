package org.mns.clubcaninbackend.service;

/**
 * Rifiuto della regola d'accesso della messaggistica: incapsula il {@link MessageRejectionReason}
 * (status HTTP + messaggio) deciso dal {@link MessagePolicy}. Mappata in risposta HTTP dal
 * {@code MessageExceptionHandler}.
 */
public class MessageException extends RuntimeException {

    private final MessageRejectionReason reason;

    public MessageException(MessageRejectionReason reason) {
        super(reason.getMessage());
        this.reason = reason;
    }

    public MessageRejectionReason getReason() {
        return reason;
    }
}
