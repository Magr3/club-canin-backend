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
 * Trasforma una violazione di chiave esterna (SQLState 23503) in un 409 leggibile, invece di un 500.
 * Succede quando si cancella qualcosa che ha ancora dei figli (es. un cane con prenotazioni).
 * Le altre violazioni (unique, not null) vengono rilanciate così come sono.
 * Le FK hanno nomi espliciti (@ForeignKey), così la mappa nome -> etichetta funziona sia su H2 che su PostgreSQL.
 */
@RestControllerAdvice
public class DataIntegrityExceptionHandler {

    private static final String FOREIGN_KEY_VIOLATION = "23503";

    /** Nome della FK -> nome della tabella figlia, in francese. */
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

    /** Primo segmento del path -> soggetto in francese. */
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
            // Non è una FK: lascio passare l'eccezione.
            throw ex;
        }
        String subject = subjectOf(request);       // es. "le chien #12", o null
        String childLabel = childLabelOf(cause);    // es. "des réservations", o null
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(compose(subject, childLabel)));
    }

    private static boolean isForeignKeyViolation(Throwable cause) {
        if (cause instanceof SQLException sqlException
                && FOREIGN_KEY_VIOLATION.equals(sqlException.getSQLState())) {
            return true;
        }
        // Se il SQLState non arriva, guardo se il messaggio cita una FK conosciuta.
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

    /** Da /{risorsa}/{id} ricava "le chien #12"; null se la risorsa non è nella mappa. */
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
