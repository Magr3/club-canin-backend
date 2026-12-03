package org.mns.clubcaninbackend.security;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Permette di modificare il proprio profilo: passano coach, admin e soci attivi, non un socio sospeso.
 * La regola è in AppUser.isProfileWritable().
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("principal.appUser.profileWritable")
public @interface CanWriteOwnProfile {
}
