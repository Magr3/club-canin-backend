package org.mns.clubcaninbackend.dto;

/**
 * Forma minima dell'errore consumata dalla UI: un solo campo {@code message}, mostrato
 * tale e quale all'utente (contratto 05b). Lo status HTTP porta la semantica (422/403/409).
 */
public record ApiError(String message) {
}
