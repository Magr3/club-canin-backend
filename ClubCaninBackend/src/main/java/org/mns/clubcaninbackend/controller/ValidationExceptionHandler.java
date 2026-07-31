package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dto.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * Mappa un fallimento di bean-validation su {@code @RequestBody} ({@link MethodArgumentNotValidException})
 * in un <b>400</b> con un {@link ApiError}, coerente con gli altri handler ({@code BookingExceptionHandler},
 * {@code CoachLifecycleExceptionHandler}, ...).
 *
 * <p>Oltre a dare un contratto d'errore esplicito, risolvere qui l'eccezione <b>evita del tutto</b> il
 * percorso rotto del bug 40: senza handler la validazione risolveva a 400 via {@code sendError}, che
 * innescava un ERROR dispatch verso {@code /error} dove — saltato dal {@code JwtFilter} — il
 * {@code SecurityContext} era vuoto e l'{@code authenticationEntryPoint} sovrascriveva il 400 con un 401.
 * Gestita nel DispatcherServlet, la risposta 400 non passa mai da {@code /error}. La difesa per costruzione
 * della classe intera ({@code /error} {@code permitAll}) vive in {@code SecurityConfig}.</p>
 */
@RestControllerAdvice
public class ValidationExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handle(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " : " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        if (message.isBlank()) {
            message = "Requête invalide.";
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError(message));
    }
}
