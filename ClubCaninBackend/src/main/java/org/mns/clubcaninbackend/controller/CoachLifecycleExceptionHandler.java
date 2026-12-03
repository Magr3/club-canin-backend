package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.CoachLifecycleException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Trasforma una CoachLifecycleException in risposta HTTP (409 o 422) con il messaggio del caso. */
@RestControllerAdvice
public class CoachLifecycleExceptionHandler {

    @ExceptionHandler(CoachLifecycleException.class)
    public ResponseEntity<ApiError> handle(CoachLifecycleException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiError(ex.getMessage()));
    }
}
