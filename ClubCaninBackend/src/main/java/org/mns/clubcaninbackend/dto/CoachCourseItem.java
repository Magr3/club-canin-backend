package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Proiezione di una seance per il <b>planning del coach</b> ({@code GET /course/mine}, caso d'uso
 * C2). Vista propria del coach autenticato: espone l'occupazione ({@code confirmedCount}/
 * {@code maxParticipants}, per la card «X/Y inscrits» di dashboard e planning) ma <b>mai</b> i
 * partecipanti ne i loro proprietari (RGPD) — niente {@code reservations}, {@code owner},
 * {@code dog}. Del coach non si ridonda nulla: e' il chiamante (dal token). Del {@code courseType}
 * bastano {@code id} e {@code name} (etichetta della séance).
 */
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

    /**
     * {@code confirmedCount} = # prenotazioni CONFIRMED (una CANCELLED non occupa, coerente col
     * catalogo); arriva gia filtrato ai soli CONFIRMED, default 0 se la seance non ne ha.
     */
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
