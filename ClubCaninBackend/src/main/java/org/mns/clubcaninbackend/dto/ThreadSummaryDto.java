package org.mns.clubcaninbackend.dto;

import java.time.LocalDateTime;

/**
 * Una riga della lista conversazioni ({@code GET /thread}). {@code hasNew} e' derivato per chi
 * chiama; {@code lastMessageFromMe} dice se l'ultimo messaggio e' suo. Con A2 (materializzazione
 * differita) ogni thread ha &ge;1 messaggio, quindi {@code lastMessageAt} e' sempre valorizzato.
 */
public record ThreadSummaryDto(
        Integer id,
        InterlocutorDto interlocutor,
        LocalDateTime lastMessageAt,
        boolean lastMessageFromMe,
        boolean hasNew
) {
}
