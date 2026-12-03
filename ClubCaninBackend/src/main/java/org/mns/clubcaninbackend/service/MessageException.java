package org.mns.clubcaninbackend.service;

/** Messaggio rifiutato: contiene il motivo (status + messaggio). */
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
