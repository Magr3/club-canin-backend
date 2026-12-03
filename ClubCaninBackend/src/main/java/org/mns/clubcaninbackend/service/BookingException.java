package org.mns.clubcaninbackend.service;

/** Prenotazione rifiutata: contiene il motivo (status HTTP + messaggio). */
public class BookingException extends RuntimeException {

    private final BookingRejectionReason reason;

    public BookingException(BookingRejectionReason reason) {
        super(reason.getMessage());
        this.reason = reason;
    }

    public BookingRejectionReason getReason() {
        return reason;
    }
}
