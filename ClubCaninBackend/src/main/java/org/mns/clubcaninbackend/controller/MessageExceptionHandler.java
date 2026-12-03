package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.MessageException;
import org.mns.clubcaninbackend.service.MessageRejectionReason;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Trasforma una MessageException in 403 con il messaggio in francese. */
@RestControllerAdvice
public class MessageExceptionHandler {

    @ExceptionHandler(MessageException.class)
    public ResponseEntity<ApiError> handle(MessageException ex) {
        MessageRejectionReason reason = ex.getReason();
        return ResponseEntity.status(reason.getStatus()).body(new ApiError(reason.getMessage()));
    }
}
