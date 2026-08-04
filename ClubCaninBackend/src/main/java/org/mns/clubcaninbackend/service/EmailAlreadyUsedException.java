package org.mns.clubcaninbackend.service;

/**
 * L'email proposta appartiene gia a un {@code AppUser} (409). Sollevata dai tre punti di creazione di un
 * account — {@code POST /member}, {@code POST /coach}, {@code POST /api/auth/register} — che verificano
 * l'unicita <b>prima</b> del save, perche la violazione dell'indice UNIQUE risalirebbe come
 * {@code DataIntegrityViolationException} non-FK, che l'advice rilancia deliberatamente &rarr; 500.
 *
 * <p><b>Perche un'eccezione e non un {@code ResponseEntity} col corpo, che sarebbe stato una riga</b>
 * (ticket 50): {@code createMember} e {@code createCoach} portano {@code @JsonView} sul metodo, e il
 * progetto disabilita {@code MapperFeature.DEFAULT_VIEW_INCLUSION} (invariante del ticket 09). Una vista
 * attiva su un {@code ApiError} — che non ha annotazioni di vista — non seleziona <b>nessuna</b> proprieta:
 * il corpo usciva <b>vuoto</b> ({@code {}}) e il 409 restava nudo lo stesso, in silenzio. I metodi di un
 * {@code @RestControllerAdvice} non ereditano la vista del controller, quindi il messaggio esce.
 *
 * <p>E il rovescio del difetto che questo ticket corregge: la si sarebbe scoperta solo leggendo il corpo di
 * una risposta d'errore — cosa che nessuno fa finche un test non lo asserisce.
 */
public class EmailAlreadyUsedException extends RuntimeException {

    public EmailAlreadyUsedException(String message) {
        super(message);
    }
}
