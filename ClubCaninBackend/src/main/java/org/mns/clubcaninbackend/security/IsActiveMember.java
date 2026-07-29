package org.mns.clubcaninbackend.security;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Richiede un membre attivo: gate delle scritture di gestione (cani, profilo, annullamento).
 * Un membre suspendu legge tutto ma non scrive (salvo la messaggeria, unico canale verso
 * l'amministrazione). Il predicato vive sull'entita ({@link org.mns.clubcaninbackend.model.AppUser#isActiveMember()}):
 * niente {@code instanceof} qui, l'annotazione resta stupida.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("principal.appUser.activeMember")
public @interface IsActiveMember {
}
