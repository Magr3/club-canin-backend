package org.mns.clubcaninbackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body di POST /thread/{id}/message: solo il testo. Mittente dal token, conversazione dal path. */
public record SendMessageRequest(
        @NotBlank @Size(max = 2000) String content
) {
}
