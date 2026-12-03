package org.mns.clubcaninbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body di POST /messages: destinatario e testo del primo messaggio.
 * La conversazione viene creata solo con il primo messaggio, così non esistono conversazioni vuote.
 * Il mittente viene dal JWT.
 */
public record NewMessageRequest(
        @NotNull Integer recipientId,
        @NotBlank @Size(max = 2000) String content
) {
}
