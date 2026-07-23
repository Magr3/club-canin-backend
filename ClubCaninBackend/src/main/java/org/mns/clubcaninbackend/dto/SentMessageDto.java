package org.mns.clubcaninbackend.dto;

/**
 * Risposta di {@code POST /messages} (A2): l'id del thread (get-or-create della coppia) e il
 * {@link MessageDto} appena creato. Il FE naviga a {@code messagerie/:threadId} usando {@code threadId}.
 */
public record SentMessageDto(Integer threadId, MessageDto message) {
}
