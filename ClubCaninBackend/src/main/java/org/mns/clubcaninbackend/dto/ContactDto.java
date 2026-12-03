package org.mns.clubcaninbackend.dto;

/** Contatto in rubrica. Per un admin il nome mostrato è sempre "Club Canin (Administration)". */
public record ContactDto(Integer id, String displayName, String role) {
}
