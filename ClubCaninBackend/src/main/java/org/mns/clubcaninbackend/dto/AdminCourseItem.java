package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Séance per la lista admin: tutte, passate e future, con posti occupati/max.
 * Niente dati su partecipanti o proprietari.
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
