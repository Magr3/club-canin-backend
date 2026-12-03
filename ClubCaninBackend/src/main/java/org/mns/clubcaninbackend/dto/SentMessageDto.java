package org.mns.clubcaninbackend.dto;

/** Risposta di POST /messages: id della conversazione e messaggio creato. */
public record SentMessageDto(Integer threadId, MessageDto message) {
}
