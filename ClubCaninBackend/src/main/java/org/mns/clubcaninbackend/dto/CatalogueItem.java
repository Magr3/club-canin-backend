package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Séance nel catalogo pubblico: solo i posti liberi, nessun dato sui partecipanti (RGPD).
 * Del coach solo nome e cognome.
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

    /** ageMax null = nessun limite (es. Adulte). */
    public record CourseTypeSummary(
            Integer id,
            String name,
            String description,
            Integer ageMin,
            Integer ageMax,
            String image
    ) {}

    public record CoachSummary(Integer id, String firstName, String lastName) {}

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
