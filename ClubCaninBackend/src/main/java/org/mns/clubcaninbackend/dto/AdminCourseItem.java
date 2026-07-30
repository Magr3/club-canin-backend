package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Proiezione di una seance per la <b>vista di gestione dell'admin</b> ({@code GET /course/list},
 * maquette {@code 04_cours_seances_liste}). A differenza del catalogo pubblico ({@link CatalogueItem},
 * scoping pubblico-futuro con {@code freePlaces}), qui l'admin vede <b>tutte</b> le seance — passate e
 * future, in ogni stato — con l'occupazione in forma «occupati/max» ({@code confirmedCount}/
 * {@code maxParticipants}, come la card «Places» della maquette). Superficie diversa dal catalogo,
 * non un suo allargamento.
 *
 * <p>Come le altre projection di seance non espone <b>mai</b> partecipanti ne proprietari (RGPD):
 * niente {@code reservations}, {@code owner}, {@code dog}, {@code minParticipants}, {@code password}.
 * Del {@code courseType} bastano {@code id} e {@code name} (etichetta + pallino colore lato FE); del
 * coach {@code id/firstName/lastName} (nome abbreviato + mini-avatar lato FE).
 */
public record AdminCourseItem(
        Integer id,
        CourseTypeSummary courseType,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        CoachSummary coach,
        int confirmedCount,
        Integer maxParticipants,
        CourseStatus courseStatus
) {

    public record CourseTypeSummary(Integer id, String name) {}

    public record CoachSummary(Integer id, String firstName, String lastName) {}

    /**
     * {@code confirmedCount} = # prenotazioni CONFIRMED (una CANCELLED non occupa, coerente con
     * catalogo e planning coach); arriva gia filtrato ai soli CONFIRMED, default 0 se la seance non
     * ne ha.
     */
    public static AdminCourseItem of(Course course, long confirmedCount) {
        CourseType type = course.getCourseType();
        Coach coach = course.getCoach();
        return new AdminCourseItem(
                course.getId(),
                new CourseTypeSummary(type.getId(), type.getName()),
                course.getDate(),
                course.getStartTime(),
                course.getEndTime(),
                new CoachSummary(coach.getId(), coach.getFirstName(), coach.getLastName()),
                (int) confirmedCount,
                course.getMaxParticipants(),
                course.getCourseStatus()
        );
    }
}
