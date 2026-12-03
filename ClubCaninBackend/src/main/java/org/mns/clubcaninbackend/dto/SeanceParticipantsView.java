package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseType;
import org.mns.clubcaninbackend.model.Reservation;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Scheda séance del coach: intestazione + partecipanti CONFIRMED. */
public record SeanceParticipantsView(
        Integer id,
        LocalDate date,
        CourseTypeSummary courseType,
        int confirmedCount,
        Integer maxParticipants,
        List<ParticipantView> participants
) {

    public record CourseTypeSummary(Integer id, String name) {}

    /** skillsByDog arriva da una sola query; un cane senza competenze non è nella mappa (lista vuota). */
    public static SeanceParticipantsView of(Course course, List<Reservation> confirmed,
                                            Map<Integer, List<AcquiredSkill>> skillsByDog) {
        CourseType type = course.getCourseType();
        List<ParticipantView> participants = confirmed.stream()
                .map(Reservation::getDog)
                .map(dog -> ParticipantView.of(
                        dog, skillsByDog.getOrDefault(dog.getId(), List.of())))
                .toList();
        return new SeanceParticipantsView(
                course.getId(),
                course.getDate(),
                new CourseTypeSummary(type.getId(), type.getName()),
                participants.size(),
                course.getMaxParticipants(),
                participants
        );
    }
}
