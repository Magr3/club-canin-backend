package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.AppUser;

import java.time.LocalDate;

/**
 * Risposta di GET /profile/me per qualsiasi ruolo.
 * Uso un DTO per non esporre la password e per aggiungere il ruolo (USER, COACH o ADMIN),
 * che non è una colonna ma dipende dal tipo di utente.
 */
public record ProfileResponse(
        Integer id,
        String firstName,
        String lastName,
        String email,
        String phoneNumber,
        String photo,
        LocalDate registrationDate,
        Boolean isAdmin,
        String role) {

    public static ProfileResponse of(AppUser user, String role) {
        return new ProfileResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getPhoto(),
                user.getRegistrationDate(),
                user.getIsAdmin(),
                role);
    }
}
