package org.mns.clubcaninbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Corpo di {@code POST /thread/{id}/message}: solo il testo. Mittente e conversazione arrivano dal
 * token e dal path, mai dal body. {@code content} obbligatorio e <= 2000 caratteri (400 altrimenti).
 */
public record SendMessageRequest(
        @NotBlank @Size(max = 2000) String content
) {
}
