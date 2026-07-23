package org.mns.clubcaninbackend.dto;

/**
 * L'altro capo di una conversazione rispetto a chi chiama. {@code displayName} e' mascherato
 * «Club Canin (Administration)» quando l'interlocutore e' un admin (mai il nome reale).
 */
public record InterlocutorDto(String displayName, String role) {
}
