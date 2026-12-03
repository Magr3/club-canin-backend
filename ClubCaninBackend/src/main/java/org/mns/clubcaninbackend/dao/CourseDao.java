package org.mns.clubcaninbackend.dao;

import jakarta.persistence.LockModeType;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CourseDao extends JpaRepository<Course, Integer> {

    /**
     * Legge il corso con un lock pessimistico (SELECT ... FOR UPDATE).
     * Due prenotazioni sulla stessa séance aspettano l'una l'altra, così il conteggio dei posti resta giusto.
     * Vedi ReservationService.book.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Course c WHERE c.id = :id")
    Optional<Course> findByIdForUpdate(@Param("id") Integer id);

    /** Il coach ha séance da oggi in poi? Se sì non si può disattivare. */
    @Query("SELECT COUNT(c) > 0 FROM Course c WHERE c.coach.id = :coachId AND c.date >= :today")
    boolean existsUpcomingByCoach(@Param("coachId") Integer coachId, @Param("today") LocalDate today);

    /**
     * Séance da oggi in poi, per il catalogo pubblico.
     * Filtro sulla data e non sullo stato: le séance annullate future restano visibili.
     */
    @Query("SELECT c FROM Course c WHERE c.date >= :today")
    List<Course> findUpcoming(@Param("today") LocalDate today);

    /** Planning di un coach, ordinato per data e ora. */
    @Query("SELECT c FROM Course c WHERE c.coach.id = :coachId ORDER BY c.date, c.startTime")
    List<Course> findByCoach(@Param("coachId") Integer coachId);

    /**
     * Tutte le séance per l'admin (anche passate), con tipo e coach nella stessa query.
     * Filtri opzionali: se il parametro è null il filtro non si applica.
     * Ordine decrescente: in alto le più recenti.
     */
    @Query("""
            SELECT c FROM Course c
            JOIN FETCH c.courseType
            JOIN FETCH c.coach
            WHERE (:status IS NULL OR c.courseStatus = :status)
              AND (:coachId IS NULL OR c.coach.id = :coachId)
            ORDER BY c.date DESC, c.startTime DESC
            """)
    List<Course> findForAdmin(@Param("status") CourseStatus status,
                              @Param("coachId") Integer coachId);

    /** Séance tra start e end inclusi, senza le annullate (per il KPI della settimana). */
    @Query("""
            SELECT COUNT(c) FROM Course c
            WHERE c.date BETWEEN :start AND :end
              AND c.courseStatus <> org.mns.clubcaninbackend.model.CourseStatus.CANCELLED
            """)
    long countNonCancelledByDateBetween(@Param("start") LocalDate start, @Param("end") LocalDate end);

    /**
     * Somma dei posti delle séance future OPEN (denominatore del tasso di riempimento).
     * COALESCE restituisce 0 invece di null quando non ci sono séance.
     */
    @Query("""
            SELECT COALESCE(SUM(c.maxParticipants), 0) FROM Course c
            WHERE c.courseStatus = org.mns.clubcaninbackend.model.CourseStatus.OPEN
              AND c.date >= :today
            """)
    long sumMaxParticipantsOpenUpcoming(@Param("today") LocalDate today);
}
