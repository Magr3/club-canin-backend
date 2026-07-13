package org.mns.clubcaninbackend.service;

/**
 * Rifiuto della regola di accettazione: incapsula il {@link BookingRejectionReason}
 * (status HTTP + messaggio) deciso dal {@link BookingPolicy}. Mappata in risposta HTTP
 * dal {@code BookingExceptionHandler}.
 */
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
