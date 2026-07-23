package org.mns.clubcaninbackend.dto;

import java.time.LocalDateTime;

/**
 * Una riga della lista conversazioni ({@code GET /thread}). {@code hasNew} e' derivato per chi
 * chiama; {@code lastMessageAt} e' {@code null} per una conversazione appena aperta senza messaggi
 * (allora {@code hasNew} e {@code lastMessageFromMe} sono {@code false}).
 */
public record ThreadSummaryDto(
        Integer id,
        InterlocutorDto interlocutor,
        LocalDateTime lastMessageAt,
        boolean lastMessageFromMe,
        boolean hasNew
) {
}
