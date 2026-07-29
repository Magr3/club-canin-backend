package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.CoachLifecycleException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Mappa un {@link CoachLifecycleException} (rifiuto di una regola del ciclo di vita del coach) nella
 * risposta HTTP: lo status della regola (409 disattivazione con seance a venir / 422 coach INACTIVE
 * non assegnabile) e un body {@code {message}} col testo del caso, coerente con
 * {@code BookingExceptionHandler}/{@code DataIntegrityExceptionHandler}.
 */
@RestControllerAdvice
public class CoachLifecycleExceptionHandler {

    @ExceptionHandler(CoachLifecycleException.class)
    public ResponseEntity<ApiError> handle(CoachLifecycleException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiError(ex.getMessage()));
    }
}
