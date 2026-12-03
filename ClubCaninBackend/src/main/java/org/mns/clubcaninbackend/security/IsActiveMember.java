package org.mns.clubcaninbackend.security;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Richiede un socio attivo. Un socio sospeso può leggere ma non modificare cani, profilo o prenotazioni.
 * La regola è in AppUser.isActiveMember().
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("principal.appUser.activeMember")
public @interface IsActiveMember {
}
