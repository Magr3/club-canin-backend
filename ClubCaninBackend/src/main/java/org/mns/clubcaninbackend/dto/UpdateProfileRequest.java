package org.mns.clubcaninbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo della modifica self-service del proprio profilo ({@code PUT /member/me}).
 * <p>
 * Contiene <b>solo</b> i campi che il Membre puo modificare da se. I campi sensibili
 * ({@code id, email, registrationDate, isAdmin, memberStatus}) non sono qui per costruzione:
 * cosi non sono nemmeno esprimibili nel corpo e un tentativo di tamper (auto-promozione ad
 * admin, auto-riattivazione da SUSPENDED) e impossibile a monte, non «ripulito» a valle.
 * <p>
 * Il <b>cambio password NON e qui</b>: richiede la {@code currentPassword} (altrimenti chi possiede
 * il solo token escluderebbe il proprietario) e vive in un endpoint dedicato ({@code POST
 * /member/me/password}, ticket separato). {@code email} non e modificabile: cambiarla richiede una
 * rivalidazione (jeton de verification), quindi resta fuori dal profilo self-service.
 */
public record UpdateProfileRequest(
        @NotBlank @Size(min = 2, max = 50) String firstName,
        @NotBlank @Size(min = 2, max = 50) String lastName,
        @Size(max = 20) String phoneNumber,
        @Size(max = 100) String photo) {
}
