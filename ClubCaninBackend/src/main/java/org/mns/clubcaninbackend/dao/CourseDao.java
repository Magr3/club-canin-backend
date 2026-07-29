package org.mns.clubcaninbackend.dao;

import jakarta.persistence.LockModeType;
import org.mns.clubcaninbackend.model.Course;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CourseDao extends JpaRepository<Course, Integer> {

    /**
     * Carica il corso con <b>lock pessimistico in scrittura</b> (SELECT ... FOR UPDATE):
     * serializza le prenotazioni concorrenti sulla stessa "riga calda" (la seance) per il
     * tratto conteggio-posti + insert. Vedi la motivazione della scelta del lock in
     * {@link org.mns.clubcaninbackend.service.ReservationService#book}.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Course c WHERE c.id = :id")
    Optional<Course> findByIdForUpdate(@Param("id") Integer id);

    /**
     * Il coach ha almeno una <b>seance non ancora consumata</b> ({@code date >= today}, oggi
     * incluso — stesso confine della cascata del ticket 15)? Guardia della disattivazione: un coach
     * con agenda futura non passa ad {@code INACTIVE} (prima si riassegnano le sue seance). Le
     * seance passate non contano: sono storia, il riferimento al coach resta intatto.
     */
    @Query("SELECT COUNT(c) > 0 FROM Course c WHERE c.coach.id = :coachId AND c.date >= :today")
    boolean existsUpcomingByCoach(@Param("coachId") Integer coachId, @Param("today") LocalDate today);

    /**
     * Le seance animate dal coach ({@code course.coach == coachId}), ordinate per data/ora
     * crescente: il planning del coach (caso d'uso C2). Scoping server-side dal token (anti-IDOR):
     * un coach vede solo le proprie seance, mai quelle altrui.
     */
    @Query("SELECT c FROM Course c WHERE c.coach.id = :coachId ORDER BY c.date, c.startTime")
    List<Course> findByCoach(@Param("coachId") Integer coachId);
}
