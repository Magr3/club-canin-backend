package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Member;

/**
 * Il ruolo di un {@link AppUser} nella matrice destinatari della messaggistica. Derivato dallo
 * stesso criterio della sicurezza ({@code AppUserDetails}/ADR-0002): {@code isAdmin} vince sul
 * sottotipo. Funzione <b>pura</b> (nessun DB), cosi il {@link MessagePolicy} resta testabile.
 */
public enum UserRole {

    MEMBER, COACH, ADMIN;

    public static UserRole of(AppUser user) {
        if (Boolean.TRUE.equals(user.getIsAdmin())) {
            return ADMIN;
        }
        if (user instanceof Coach) {
            return COACH;
        }
        // Un AppUser non-admin e' un Member (i bare AppUser del seed sono tutti admin).
        return MEMBER;
    }
}
