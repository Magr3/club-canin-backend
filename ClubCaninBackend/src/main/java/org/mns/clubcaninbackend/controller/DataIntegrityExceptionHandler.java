package org.mns.clubcaninbackend.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.mns.clubcaninbackend.dto.ApiError;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mappa una violazione di chiave esterna ({@link DataIntegrityViolationException} con SQLState
 * {@code 23503}: tipicamente una DELETE fisica su un'entità ancora referenziata) in un <b>409</b>
 * con {@link ApiError} leggibile — <b>mai</b> il messaggio SQL grezzo nel body. Il testo dice
 * <i>cosa</i> (entità + id ricavati dal path della richiesta) e <i>perché</i> (tabella figlia
 * bloccante, dedotta dal nome del constraint e tradotta in francese).
 *
 * <p><b>Perché serve.</b> Lo schema è generato da Hibernate senza cascade: ogni DELETE su un
 * parent con figli lancia una violazione FK che, non gestita, diventa un 500 opaco. Qui diventa un
 * 409 informativo, coerente con {@code BookingExceptionHandler}/{@code MessageExceptionHandler}.
 *
 * <p><b>Solo FK.</b> Si interviene esclusivamente sul SQLState {@code 23503} (violazione di FK,
 * identico in H2 e PostgreSQL). Ogni altra violazione d'integrità (unique/not-null) viene
 * rilanciata invariata, per non alterare comportamenti esistenti (es. email duplicata, già gestita
 * a monte da {@code AuthController}).
 *
 * <p><b>Nomi dei constraint.</b> Le FK hanno nomi espliciti via {@code @ForeignKey} sulle entità,
 * così la mappa {@code constraint → etichetta} è stabile e identica in H2 (test) e PostgreSQL
 * (prod). Se un constraint non è in mappa, il messaggio degrada a un fallback generico.
 */
@RestControllerAdvice
public class DataIntegrityExceptionHandler {

    /** SQLState standard della violazione di chiave esterna (H2 e PostgreSQL). */
    private static final String FOREIGN_KEY_VIOLATION = "23503";

    /** Constraint FK (nome esplicito via {@code @ForeignKey}) → etichetta francese della tabella figlia. */
    private static final Map<String, String> CHILD_LABEL_BY_CONSTRAINT = new LinkedHashMap<>();
    static {
        CHILD_LABEL_BY_CONSTRAINT.put("fk_reservation_dog", "des réservations");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_reservation_course", "des réservations");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_acquired_skill_dog", "des compétences acquises");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_acquired_skill_skill", "des compétences acquises");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_acquired_skill_coach", "des compétences acquises");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_course_coach", "des cours");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_course_course_type", "des cours");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_dog_owner", "des chiens");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_dog_breed", "des chiens");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_message_sender", "des messages");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_message_thread", "des messages");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_thread_user_low", "des conversations");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_thread_user_high", "des conversations");
        CHILD_LABEL_BY_CONSTRAINT.put("fk_cts_skill", "des types de cours");
    }

    /** Primo segmento del path REST → soggetto francese (con articolo). */
    private static final Map<String, String> SUBJECT_BY_RESOURCE = Map.ofEntries(
            Map.entry("dog", "le chien"),
            Map.entry("coach", "le coach"),
            Map.entry("member", "le membre"),
            Map.entry("user", "l'utilisateur"),
            Map.entry("course", "le cours"),
            Map.entry("course-type", "le type de cours"),
            Map.entry("breed", "la race"),
            Map.entry("skill", "la compétence")
    );

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handle(DataIntegrityViolationException ex, HttpServletRequest request) {
        Throwable cause = ex.getMostSpecificCause();
        if (!isForeignKeyViolation(cause)) {
            // Non è un conflitto di cancellazione (unique/not-null…): comportamento invariato.
            throw ex;
        }
        String subject = subjectOf(request);       // «le chien #12» oppure null
        String childLabel = childLabelOf(cause);    // «des réservations» oppure null
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(compose(subject, childLabel)));
    }

    private static boolean isForeignKeyViolation(Throwable cause) {
        if (cause instanceof SQLException sqlException
                && FOREIGN_KEY_VIOLATION.equals(sqlException.getSQLState())) {
            return true;
        }
        // Fallback: il messaggio nomina esplicitamente un FK noto (SQLState assente o non propagato).
        return childLabelOf(cause) != null;
    }

    private static String compose(String subject, String childLabel) {
        if (subject != null && childLabel != null) {
            return "Suppression impossible : " + subject + " est référencé par " + childLabel + ".";
        }
        if (subject != null) {
            return "Suppression impossible : " + subject
                    + " est référencé par d'autres données et ne peut pas être supprimé.";
        }
        return "Suppression impossible : cet élément est référencé par d'autres données "
                + "et ne peut pas être supprimé.";
    }

    /** Ricava «le chien #12» dal path {@code /{resource}/{id}}; null se la risorsa non è riconosciuta. */
    private static String subjectOf(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null) {
            return null;
        }
        String resource = null;
        String id = null;
        for (String part : uri.split("/")) {
            if (part.isBlank()) {
                continue;
            }
            if (resource == null) {
                resource = part;
            } else if (id == null && !part.isEmpty() && part.chars().allMatch(Character::isDigit)) {
                id = part;
            }
        }
        String label = resource == null ? null : SUBJECT_BY_RESOURCE.get(resource);
        if (label == null) {
            return null;
        }
        return id == null ? label : label + " #" + id;
    }

    /** Etichetta francese della tabella figlia dal nome del constraint nel messaggio; null se ignoto. */
    private static String childLabelOf(Throwable cause) {
        String text = cause == null ? null : cause.getMessage();
        if (text == null) {
            return null;
        }
        String upper = text.toUpperCase();
        for (Map.Entry<String, String> entry : CHILD_LABEL_BY_CONSTRAINT.entrySet()) {
            if (upper.contains(entry.getKey().toUpperCase())) {
                return entry.getValue();
            }
        }
        return null;
    }
}
