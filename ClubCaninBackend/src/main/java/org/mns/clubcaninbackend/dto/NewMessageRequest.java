package org.mns.clubcaninbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corpo di {@code POST /messages}: il destinatario (per id) e il testo del <b>primo</b> messaggio.
 * È così che nasce una conversazione (A2, materializzazione differita): niente thread vuoto — il
 * server fa get-or-create della coppia e salva il messaggio in un colpo solo. Il mittente NON è nel
 * body: arriva dal JWT (anti-spoofing). Forma: {@code { "recipientId": 3, "content": "…" }}.
 * L'{@code id} è un valore preso da {@code GET /contacts} (o il {@code course.coach.id} per
 * «Contacter le coach»); {@code content} obbligatorio e &lt;= 2000 caratteri (400 altrimenti).
 */
public record NewMessageRequest(
        @NotNull Integer recipientId,
        @NotBlank @Size(max = 2000) String content
) {
}
