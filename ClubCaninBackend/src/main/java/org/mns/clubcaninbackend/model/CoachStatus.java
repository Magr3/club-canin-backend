package org.mns.clubcaninbackend.model;

/**
 * Il ciclo di vita di un {@link Coach}. Solo due stati: un coach non conosce le categorie del
 * membre ({@code SUSPENDED}/{@code BANNED}). {@code INACTIVE} e' l'uscita pulita di un coach che
 * lascia il club — non un bannissement: {@code isBanned()} resta falso, il coach continua ad
 * autenticarsi e a usare la messaggeria (dottrina «risorse del club», ticket 14). E' l'analogo del
 * membre {@code SUSPENDED}, non del {@code BANNED}.
 */
public enum CoachStatus {

    ACTIVE,
    INACTIVE

}
