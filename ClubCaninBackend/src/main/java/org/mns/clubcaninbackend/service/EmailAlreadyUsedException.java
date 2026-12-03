package org.mns.clubcaninbackend.service;

/**
 * Email già usata da un altro utente (409).
 * È un'eccezione e non un ResponseEntity perché i metodi con @JsonView serializzerebbero l'ApiError vuoto.
 */
public class EmailAlreadyUsedException extends RuntimeException {

    public EmailAlreadyUsedException(String message) {
        super(message);
    }
}
