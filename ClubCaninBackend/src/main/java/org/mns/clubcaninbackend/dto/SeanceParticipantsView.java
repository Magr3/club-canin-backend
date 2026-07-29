package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseType;
import org.mns.clubcaninbackend.model.Reservation;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Proiezione della <b>scheda séance del coach</b> ({@code GET /course/{id}/participants}, casi d'uso
 * C3/C4): un piccolo header ({@code id, date, courseType, confirmedCount/maxParticipants}) e la
 * lista dei partecipanti {@code CONFIRMED} (una CANCELLED ha liberato il posto: non è più un
 * inscritto — coerente col conteggio di catalogo/planning). Projection dedicata, costruita apposta:
 * mai le entità {@code Course}/{@code Dog}/{@code Member} nude. Vedi {@link ParticipantView} per la
 * minimizzazione a finalità dichiarata del singolo partecipante (RGPD).
 */
public record SeanceParticipantsView(
        Integer id,
        LocalDate date,
        CourseTypeSummary courseType,
        int confirmedCount,
        Integer maxParticipants,
        List<ParticipantView> participants
) {

    /** Del {@code courseType} bastano {@code id} e {@code name} (etichetta della séance). */
    public record CourseTypeSummary(Integer id, String name) {}

    /**
     * Mappa la séance e le sue prenotazioni CONFIRMED (con cane+proprietario+razza già caricati)
     * in header + lista partecipanti. {@code skillsByDog} = competenze acquisite dei cani coinvolti,
     * da UNA query aggregata (no N+1), raggruppate per id-cane; un cane senza competenze non è
     * nella mappa (default lista vuota). {@code confirmedCount} = numero di partecipanti (sono tutti
     * CONFIRMED per costruzione della query).
     */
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
