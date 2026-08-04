package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.service.EmailAlreadyUsedException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Mappa un {@link EmailAlreadyUsedException} in <b>409 + {@code {message}}</b>. Lo status e fisso: c'e un
 * solo caso, e l'eccezione porta il solo testo. Coerente con gli altri advice di dominio
 * ({@code BookingExceptionHandler}, {@code CourseCapacityExceptionHandler},
 * {@code ReservationCancellationExceptionHandler}).
 *
 * <p>Vive qui, e non in un {@code ResponseEntity} dei controller, per una ragione che non e stilistica: un
 * metodo annotato {@code @JsonView} applica la vista <b>anche</b> al corpo d'errore, e con
 * {@code DEFAULT_VIEW_INCLUSION} disabilitato (ticket 09) un {@code ApiError} senza annotazioni di vista
 * verrebbe serializzato <b>vuoto</b>. Gli advice non ereditano la vista del controller.
 */
@RestControllerAdvice
public class EmailAlreadyUsedExceptionHandler {

    @ExceptionHandler(EmailAlreadyUsedException.class)
    public ResponseEntity<ApiError> handle(EmailAlreadyUsedException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(ex.getMessage()));
    }
}
