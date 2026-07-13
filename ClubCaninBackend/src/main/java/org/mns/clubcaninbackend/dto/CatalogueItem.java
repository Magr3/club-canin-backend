package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Proiezione data-minimized di una seance per il catalogo pubblico (non autenticato).
 * Espone SOLO il conteggio dei posti liberi, mai i partecipanti ne i loro proprietari:
 * niente {@code reservations}, {@code owner}, {@code minParticipants}, email o telefoni (RGPD).
 * Del coach solo id/firstName/lastName.
 */
public record CatalogueItem(
        Integer id,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        CourseStatus courseStatus,
        Integer maxParticipants,
        int freePlaces,
        CourseTypeSummary courseType,
        CoachSummary coach
) {

    /** ageMax puo essere null: band aperto (es. Adulte 24+). */
    public record CourseTypeSummary(
            Integer id,
            String name,
            String description,
            Integer ageMin,
            Integer ageMax,
            String image
    ) {}

    public record CoachSummary(Integer id, String firstName, String lastName) {}

    /**
     * Posti liberi = maxParticipants - (# prenotazioni CONFIRMED). Il conteggio arriva gia
     * filtrato ai soli CONFIRMED (una CANCELLED libera il posto); default 0 se la seance non
     * ha prenotazioni confermate.
     */
    public static CatalogueItem of(Course course, long confirmedCount) {
        CourseType type = course.getCourseType();
        Coach coach = course.getCoach();
        return new CatalogueItem(
                course.getId(),
                course.getDate(),
                course.getStartTime(),
                course.getEndTime(),
                course.getCourseStatus(),
                course.getMaxParticipants(),
                course.getMaxParticipants() - (int) confirmedCount,
                new CourseTypeSummary(
                        type.getId(),
                        type.getName(),
                        type.getDescription(),
                        type.getAgeMin(),
                        type.getAgeMax(),
                        type.getImage()),
                new CoachSummary(coach.getId(), coach.getFirstName(), coach.getLastName())
        );
    }
}
