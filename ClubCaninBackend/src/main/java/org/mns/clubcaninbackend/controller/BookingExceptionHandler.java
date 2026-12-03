package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.BookingException;
import org.mns.clubcaninbackend.service.BookingRejectionReason;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Trasforma una BookingException nella risposta HTTP (422, 403 o 409) con il messaggio del caso. */
@RestControllerAdvice
public class BookingExceptionHandler {

    @ExceptionHandler(BookingException.class)
    public ResponseEntity<ApiError> handle(BookingException ex) {
        BookingRejectionReason reason = ex.getReason();
        return ResponseEntity.status(reason.getStatus()).body(new ApiError(reason.getMessage()));
    }
}
