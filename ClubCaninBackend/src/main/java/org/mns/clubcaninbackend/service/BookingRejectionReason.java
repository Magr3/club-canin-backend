package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/**
 * Motivi di rifiuto di una prenotazione, ognuno con il suo status HTTP e il messaggio mostrato all'utente.
 * 422 = regola non rispettata, 403 = il cane non è tuo, 409 = già iscritto.
 */
public enum BookingRejectionReason {

    DOG_NOT_OWNED(HttpStatus.FORBIDDEN,
            "Ce chien ne vous appartient pas."),
    MEMBER_NOT_ACTIVE(HttpStatus.UNPROCESSABLE_ENTITY,
            "Votre compte n'est pas actif : réservation impossible."),
    COURSE_NOT_OPEN(HttpStatus.UNPROCESSABLE_ENTITY,
            "Cette séance n'est pas ouverte aux réservations."),
    COURSE_IN_PAST(HttpStatus.UNPROCESSABLE_ENTITY,
            "Cette séance est déjà passée."),
    AGE_NOT_ELIGIBLE(HttpStatus.UNPROCESSABLE_ENTITY,
            "Le chien n'est pas dans la tranche d'âge requise pour ce type de cours."),
    MISSING_REQUIRED_SKILLS(HttpStatus.UNPROCESSABLE_ENTITY,
            "Ce chien ne possède pas toutes les compétences requises pour ce cours."),
    DUPLICATE(HttpStatus.CONFLICT,
            "Ce chien est déjà inscrit à cette séance."),
    COURSE_FULL(HttpStatus.UNPROCESSABLE_ENTITY,
            "Cette séance est complète : plus aucune place disponible.");

    private final HttpStatus status;
    private final String message;

    BookingRejectionReason(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
