package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Member;

/** Ruolo di un utente per le regole della messaggistica. isAdmin ha la precedenza sul tipo. */
public enum UserRole {

    MEMBER, COACH, ADMIN;

    public static UserRole of(AppUser user) {
        if (Boolean.TRUE.equals(user.getIsAdmin())) {
            return ADMIN;
        }
        if (user instanceof Coach) {
            return COACH;
        }
        // Un utente non admin che non è Coach è un Member.
        return MEMBER;
    }
}
