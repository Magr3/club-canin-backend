package org.mns.clubcaninbackend.dto;

import java.time.LocalDateTime;

/** mine = messaggio inviato da me (calcolato dal token). */
public record MessageDto(Integer id, String content, LocalDateTime sentAt, String senderName, boolean mine) {
}
