package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.AppUser;

import java.time.LocalDate;

/**
 * Risposta di {@code GET /profile/me}: il profilo self-service <b>role-agnostic</b> di qualunque
 * {@code AppUser} (membre, coach, admin). Espone i campi comuni piu il {@code role} derivato.
 * <p>
 * E un DTO, non l'entita nuda, per due motivi: la {@code password} ({@code WRITE_ONLY}) non puo
 * trapelare per costruzione, e il {@code role} — valore <b>derivato</b> dal tipo dell'account
 * (ADR-0002), non una colonna persistita — si espone senza aggiungere un secondo deposito del ruolo
 * sull'entita. Il {@code role} e un contratto stabile per il frontend (roleGuard + redirect
 * post-login): {@code "USER" | "COACH" | "ADMIN"}, senza il prefisso interno {@code ROLE_} di Spring.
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
