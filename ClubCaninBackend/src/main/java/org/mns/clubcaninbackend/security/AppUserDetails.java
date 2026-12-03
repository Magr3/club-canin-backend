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
 * Adatta AppUser a Spring Security. Il ruolo non è una colonna:
 * isAdmin -> ROLE_ADMIN, altrimenti Coach -> ROLE_COACH e Member -> ROLE_USER.
 */
public class AppUserDetails implements UserDetails {

    private final AppUser appUser;

    public AppUserDetails(AppUser appUser) {
        this.appUser = appUser;
    }

    public AppUser getAppUser() {
        return appUser;
    }

    /** Ruolo senza il prefisso ROLE_ (ADMIN, COACH, USER). Usato anche da GET /profile/me per il frontend. */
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

    /** Un account bannato è disabilitato: il login dà 401 e anche un token ancora valido non viene accettato dal JwtFilter. */
    @Override
    public boolean isEnabled() {
        return !appUser.isBanned();
    }
}
