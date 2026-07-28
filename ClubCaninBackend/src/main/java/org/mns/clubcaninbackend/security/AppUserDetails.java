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

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        String role;
        if (Boolean.TRUE.equals(appUser.getIsAdmin())) {
            role = "ROLE_ADMIN";
        } else if (appUser instanceof Coach) {
            role = "ROLE_COACH";
        } else if (appUser instanceof Member) {
            role = "ROLE_USER";
        } else {
            return List.of();
        }
        return List.of(new SimpleGrantedAuthority(role));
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
