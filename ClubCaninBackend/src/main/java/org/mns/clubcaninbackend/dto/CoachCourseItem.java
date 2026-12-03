package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;

import java.time.LocalDate;
import java.time.LocalTime;

/** Séance nel planning del coach, con posti occupati/max ma senza i partecipanti. */
public record CoachCourseItem(
        Integer id,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,
        CourseStatus courseStatus,
        CourseTypeSummary courseType,
        int confirmedCount,
        Integer maxParticipants
) {

    public record CourseTypeSummary(Integer id, String name) {}

    public static CoachCourseItem of(Course course, long confirmedCount) {
        CourseType type = course.getCourseType();
        return new CoachCourseItem(
                course.getId(),
                course.getDate(),
                course.getStartTime(),
                course.getEndTime(),
                course.getCourseStatus(),
                new CourseTypeSummary(type.getId(), type.getName()),
                (int) confirmedCount,
                course.getMaxParticipants()
        );
    }
}
