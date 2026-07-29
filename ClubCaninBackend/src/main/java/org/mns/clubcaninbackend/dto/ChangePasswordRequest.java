package org.mns.clubcaninbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo del cambio-password self-service ({@code POST /member/me/password}).
 * <p>
 * La {@code currentPassword} e la rivalidazione che chiude la falla del token rubato: scorporare il
 * cambio password da {@code PUT /member/me} impedisce che chi possiede il solo JWT (sessione rubata)
 * cambi la password <b>senza</b> conoscere quella corrente, escludendo cosi il legittimo proprietario.
 * Il minimo su {@code newPassword} vale come per la registrazione (8 caratteri).
 */
public record ChangePasswordRequest(
        @NotBlank String currentPassword,
        @NotBlank @Size(min = 8) String newPassword) {
}
