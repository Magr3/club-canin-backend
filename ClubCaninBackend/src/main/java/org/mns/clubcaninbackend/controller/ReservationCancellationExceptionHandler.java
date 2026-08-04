package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.ReservationCancellationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Mappa un {@link ReservationCancellationException} (rifiuto della regola di annullamento di una
 * prenotazione) nella risposta HTTP: lo status della regola (409 seance gia passata) e un body
 * {@code {message}} col testo del caso. Coerente con {@code CourseCancellationExceptionHandler} /
 * {@code CourseCapacityExceptionHandler} / {@code BookingExceptionHandler}.
 */
@RestControllerAdvice
public class ReservationCancellationExceptionHandler {

    @ExceptionHandler(ReservationCancellationException.class)
    public ResponseEntity<ApiError> handle(ReservationCancellationException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiError(ex.getMessage()));
    }
}
