package org.mns.clubcaninbackend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Corpo di {@code POST /thread}: solo il destinatario (per id). Il mittente NON e' nel body —
 * arriva dal JWT (anti-spoofing). Forma: {@code { "recipient": { "id": 3 } }}. L'{@code id} e' un
 * valore preso da {@code GET /contacts} (o il {@code course.coach.id} per «Contacter le coach»).
 */
public record StartThreadRequest(
        @NotNull @Valid IdRef recipient
) {
    public record IdRef(@NotNull Integer id) {}

    public Integer recipientId() {
        return recipient.id();
    }
}
