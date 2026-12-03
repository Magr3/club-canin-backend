package org.mns.clubcaninbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body della modifica del profilo: solo i campi che l'utente può cambiare.
 * Email, stato e ruolo non ci sono, quindi non si possono modificare da qui.
 * La password ha un endpoint a parte perché richiede quella attuale.
 */
public record UpdateProfileRequest(
        @NotBlank @Size(min = 2, max = 50) String firstName,
        @NotBlank @Size(min = 2, max = 50) String lastName,
        @Size(max = 20) String phoneNumber,
        @Size(max = 100) String photo) {
}
