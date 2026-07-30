package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.CourseCancellationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Mappa un {@link CourseCancellationException} (rifiuto della regola di annullamento a cascata di una
 * seance) nella risposta HTTP: lo status della regola (409 seance gia passata) e un body
 * {@code {message}} col testo del caso, coerente con
 * {@code CoachLifecycleExceptionHandler}/{@code BookingExceptionHandler}.
 */
@RestControllerAdvice
public class CourseCancellationExceptionHandler {

    @ExceptionHandler(CourseCancellationException.class)
    public ResponseEntity<ApiError> handle(CourseCancellationException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiError(ex.getMessage()));
    }
}
