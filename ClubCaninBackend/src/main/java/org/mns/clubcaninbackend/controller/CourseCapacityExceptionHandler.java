package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.CourseCapacityException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Mappa un {@link CourseCapacityException} (rifiuto della regola di capienza di una seance) nella
 * risposta HTTP: lo status della regola (422 capienza sotto le prenotazioni confermate) e un body
 * {@code {message}} col testo del caso — che riporta <b>quante</b> sono le confermate, perche' l'admin
 * possa decidere. Coerente con {@code CoachLifecycleExceptionHandler} /
 * {@code CourseCancellationExceptionHandler} / {@code BookingExceptionHandler}.
 */
@RestControllerAdvice
public class CourseCapacityExceptionHandler {

    @ExceptionHandler(CourseCapacityException.class)
    public ResponseEntity<ApiError> handle(CourseCapacityException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiError(ex.getMessage()));
    }
}
