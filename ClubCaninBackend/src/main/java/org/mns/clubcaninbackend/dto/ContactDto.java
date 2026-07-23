package org.mns.clubcaninbackend.dto;

/**
 * Una voce della rubrica ({@code GET /contacts}): con chi puoi iniziare una conversazione. L'{@code id}
 * si passa come {@code recipientId} a {@code POST /messages}. Per un admin {@code displayName} e' mascherato «Club Canin
 * (Administration)» e {@code role} = {@code "ADMIN"} (mai il nome reale).
 */
public record ContactDto(Integer id, String displayName, String role) {
}
