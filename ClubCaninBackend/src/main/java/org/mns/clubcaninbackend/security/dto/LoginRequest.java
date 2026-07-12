package org.mns.clubcaninbackend.security.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Credenziali di login. */
public record LoginRequest(
        @NotBlank @Email String email,
        @NotBlank String password) {
}
