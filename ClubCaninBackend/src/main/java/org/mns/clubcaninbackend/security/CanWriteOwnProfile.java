package org.mns.clubcaninbackend.security;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Autorise l'ecriture du <b>propre</b> profil de l'appelant, quel que soit son role. A la difference
 * de {@link IsActiveMember} (reserve aux membres actifs), ce gate laisse passer coach et admin — qui
 * n'ont pas de statut de suspension — tout en refusant un membre suspendu. Le predicat vit sur
 * l'entite ({@link org.mns.clubcaninbackend.model.AppUser#isProfileWritable()}) : pas d'{@code instanceof}
 * ici, l'annotation reste stupide.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("principal.appUser.profileWritable")
public @interface CanWriteOwnProfile {
}
