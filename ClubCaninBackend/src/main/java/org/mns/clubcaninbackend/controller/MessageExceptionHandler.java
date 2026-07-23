package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.MessageException;
import org.mns.clubcaninbackend.service.MessageRejectionReason;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Mappa un {@link MessageException} (rifiuto della regola d'accesso della messaggistica) nella
 * risposta HTTP: lo status del motivo (403) e un body {@code {message}} col testo FR specifico,
 * mostrato tale e quale all'utente. Stesso pattern di {@code BookingExceptionHandler}.
 */
@RestControllerAdvice
public class MessageExceptionHandler {

    @ExceptionHandler(MessageException.class)
    public ResponseEntity<ApiError> handle(MessageException ex) {
        MessageRejectionReason reason = ex.getReason();
        return ResponseEntity.status(reason.getStatus()).body(new ApiError(reason.getMessage()));
    }
}
