package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.ReservationCancellationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Trasforma una ReservationCancellationException in 409 con il messaggio del caso. */
@RestControllerAdvice
public class ReservationCancellationExceptionHandler {

    @ExceptionHandler(ReservationCancellationException.class)
    public ResponseEntity<ApiError> handle(ReservationCancellationException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiError(ex.getMessage()));
    }
}
