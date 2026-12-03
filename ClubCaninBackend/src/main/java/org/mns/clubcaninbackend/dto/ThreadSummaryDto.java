package org.mns.clubcaninbackend.dto;

import java.time.LocalDateTime;

/** Riga della lista conversazioni. hasNew e lastMessageFromMe dipendono da chi chiama. */
public record ThreadSummaryDto(
        Integer id,
        InterlocutorDto interlocutor,
        LocalDateTime lastMessageAt,
        boolean lastMessageFromMe,
        boolean hasNew
) {
}
