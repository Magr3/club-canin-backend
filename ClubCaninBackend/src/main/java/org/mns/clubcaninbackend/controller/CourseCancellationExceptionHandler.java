package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.CourseCancellationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Trasforma una CourseCancellationException in 409 con il messaggio del caso. */
@RestControllerAdvice
public class CourseCancellationExceptionHandler {

    @ExceptionHandler(CourseCancellationException.class)
    public ResponseEntity<ApiError> handle(CourseCancellationException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiError(ex.getMessage()));
    }
}
