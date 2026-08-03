package org.mns.clubcaninbackend.service;

import org.springframework.http.HttpStatus;

/**
 * Rifiuto della regola di <b>capienza</b> di una seance: {@code maxParticipants} non puo' scendere
 * sotto il numero di prenotazioni gia' {@code CONFIRMED}. Porta lo status HTTP e il messaggio da
 * mostrare tale e quale all'utente, mappato in risposta {@code {message}} dal
 * {@code CourseCapacityExceptionHandler} — stesso stile dei duali {@code CoachLifecycleException} e
 * {@code CourseCancellationException}.
 *
 * <p><b>Caso 422:</b> portare una seance piena da 8 a 3 posti produceva un'occupazione impossibile
 * («6/3» nella lista admin) e, peggio, {@code freePlaces} NEGATIVO nel catalogo PUBBLICO — il DTO
 * {@code CatalogueItem} calcola {@code max - confirmed} senza clamp. Il clamp lato catalogo non
 * sarebbe stato la correzione giusta: avrebbe <i>nascosto</i> un dato incoerente invece di impedirne
 * la creazione. L'invariante «confirmed &le; max» si difende dove viene violata, cioe' in scrittura.
 * Nessuna prenotazione viene mai espulsa d'ufficio per far posto a una capienza piu' bassa: chi ha
 * un posto confermato lo conserva.
 */
public class CourseCapacityException extends RuntimeException {

    private final HttpStatus status;

    public CourseCapacityException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
