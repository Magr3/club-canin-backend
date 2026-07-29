package org.mns.clubcaninbackend.security;

import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Member;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Adatta un {@link AppUser} a Spring Security. Il ruolo NON e un campo esplicito:
 * si deriva dall'account (ADR-0002) — isAdmin -> ROLE_ADMIN; altrimenti sottotipo
 * Coach -> ROLE_COACH, Member -> ROLE_USER.
 */
public class AppUserDetails implements UserDetails {

    private final AppUser appUser;

    public AppUserDetails(AppUser appUser) {
        this.appUser = appUser;
    }

    public AppUser getAppUser() {
        return appUser;
    }

    /**
     * Il ruolo d'API, derivato dall'account (ADR-0002), <b>senza</b> il prefisso {@code ROLE_} interno
     * di Spring: {@code ADMIN} / {@code COACH} / {@code USER}. Unica fonte della derivazione — riusata
     * sia da {@link #getAuthorities()} (che antepone {@code ROLE_}) sia dal profilo self-service
     * ({@code GET /profile/me}) per esporlo al frontend. {@code null} se l'account non e riconducibile
     * a nessun ruolo (mai in pratica: ogni account e Member, Coach o admin).
     */
    public String getRole() {
        if (Boolean.TRUE.equals(appUser.getIsAdmin())) {
            return "ADMIN";
        } else if (appUser instanceof Coach) {
            return "COACH";
        } else if (appUser instanceof Member) {
            return "USER";
        }
        return null;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        String role = getRole();
        if (role == null) {
            return List.of();
        }
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getPassword() {
        return appUser.getPassword();
    }

    @Override
    public String getUsername() {
        return appUser.getEmail();
    }

    /**
     * Un compte banni est desactive : login refuse (DisabledException -> 401) et, cote JwtFilter,
     * requete non authentifiee meme avec un jeton encore valide. La regle vit sur l'entite
     * (AppUser.isBanned) : pas d'instanceof ici, le wrapper reste stupide.
     */
    @Override
    public boolean isEnabled() {
        return !appUser.isBanned();
    }
}
