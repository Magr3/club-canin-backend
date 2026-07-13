package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.BookingException;
import org.mns.clubcaninbackend.service.BookingRejectionReason;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Mappa un {@link BookingException} (rifiuto della regola di accettazione) nella risposta HTTP:
 * lo status del motivo (422 dominio / 403 proprieta / 409 duplicato) e un body {@code {message}}
 * col testo specifico del caso, cosi il jeu d'essai e leggibile lato utente.
 */
@RestControllerAdvice
public class BookingExceptionHandler {

    @ExceptionHandler(BookingException.class)
    public ResponseEntity<ApiError> handle(BookingException ex) {
        BookingRejectionReason reason = ex.getReason();
        return ResponseEntity.status(reason.getStatus()).body(new ApiError(reason.getMessage()));
    }
}
