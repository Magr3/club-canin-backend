package org.mns.clubcaninbackend.dto;

/** Errore restituito al frontend: solo un messaggio da mostrare all'utente. */
public record ApiError(String message) {
}
