package org.mns.clubcaninbackend.security.dto;

/** Risposta di login: il JWT da allegare alle richieste successive. */
public record AuthResponse(String token) {
}
