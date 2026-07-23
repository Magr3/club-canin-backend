package org.mns.clubcaninbackend.dto;

import java.time.LocalDateTime;

/**
 * Un messaggio esposto nella vista fil. {@code mine} = l'ho inviato io (dal token, non dal body).
 * {@code senderName} e' mascherato «Club Canin (Administration)» se il mittente e' un admin.
 */
public record MessageDto(Integer id, String content, LocalDateTime sentAt, String senderName, boolean mine) {
}
