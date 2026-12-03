package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.CourseCapacityException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Trasforma una CourseCapacityException in 422. Il messaggio dice quante prenotazioni confermate ci sono. */
@RestControllerAdvice
public class CourseCapacityExceptionHandler {

    @ExceptionHandler(CourseCapacityException.class)
    public ResponseEntity<ApiError> handle(CourseCapacityException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new ApiError(ex.getMessage()));
    }
}
