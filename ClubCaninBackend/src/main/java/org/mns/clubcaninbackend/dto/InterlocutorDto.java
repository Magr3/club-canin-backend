package org.mns.clubcaninbackend.dto;

/** L'altra persona della conversazione. Se è un admin il nome è "Club Canin (Administration)". */
public record InterlocutorDto(String displayName, String role) {
}
