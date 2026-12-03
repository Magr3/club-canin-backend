package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.model.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ReservationDao extends JpaRepository<Reservation, Reservation.Key> {

    /** Prenotazioni CONFIRMED per corso in una sola query (per i posti liberi). */
    @Query("""
            SELECT r.course.id AS courseId, COUNT(r) AS confirmedCount
            FROM Reservation r
            WHERE r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
            GROUP BY r.course.id
            """)
    List<CourseConfirmedCount> countConfirmedByCourse();

    /** Chiamata mentre il corso è bloccato dal lock, così il numero di posti non cambia nel frattempo. */
    @Query("""
            SELECT COUNT(r) FROM Reservation r
            WHERE r.course.id = :courseId AND r.reservationStatus = :status
            """)
    long countByCourseAndStatus(@Param("courseId") Integer courseId,
                                @Param("status") ReservationStatus status);

    /** Tutte le prenotazioni di un socio, ordinate per data del corso. */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.dog.owner.id = :ownerId
            ORDER BY r.course.date, r.course.startTime
            """)
    List<Reservation> findByOwner(@Param("ownerId") Integer ownerId);

    /** Prossime prenotazioni CONFIRMED di un socio, per la dashboard. */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.dog.owner.id = :ownerId
              AND r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
              AND r.course.date >= :today
            ORDER BY r.course.date, r.course.startTime
            """)
    List<Reservation> findUpcomingByOwner(@Param("ownerId") Integer ownerId,
                                          @Param("today") LocalDate today);

    /**
     * Soci che hanno almeno un cane iscritto (non annullato) ai corsi del coach.
     * Un coach può scrivere solo ai suoi allievi, non a tutto il club.
     */
    @Query("""
            SELECT DISTINCT r.dog.owner FROM Reservation r
            WHERE r.course.coach.id = :coachId
              AND r.reservationStatus <> org.mns.clubcaninbackend.model.ReservationStatus.CANCELLED
            """)
    List<Member> findDistinctOwnersByCoach(@Param("coachId") Integer coachId);

    /**
     * True se il cane ha partecipato ad almeno una séance del coach (prenotazione non annullata).
     * Serve per permettere al coach di validare una competenza solo ai cani che ha seguito.
     */
    @Query("""
            SELECT (COUNT(r) > 0) FROM Reservation r
            WHERE r.dog.id = :dogId
              AND r.course.coach.id = :coachId
              AND r.reservationStatus <> org.mns.clubcaninbackend.model.ReservationStatus.CANCELLED
            """)
    boolean existsNonCancelledByDogAndCoach(@Param("dogId") Integer dogId,
                                            @Param("coachId") Integer coachId);

    /** Partecipanti CONFIRMED di una séance, con cane, proprietario e razza nella stessa query. */
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.dog d
            JOIN FETCH d.owner
            JOIN FETCH d.breed
            WHERE r.course.id = :courseId
              AND r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
            ORDER BY d.name, d.id
            """)
    List<Reservation> findConfirmedParticipants(@Param("courseId") Integer courseId);

    /**
     * Prenotazioni future non annullate di un socio: vengono annullate quando il socio è sospeso o bannato.
     * Quelle passate non si toccano.
     */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.dog.owner.id = :ownerId
              AND r.course.date >= :today
              AND r.reservationStatus <> org.mns.clubcaninbackend.model.ReservationStatus.CANCELLED
            """)
    List<Reservation> findUpcomingNonCancelledByOwner(@Param("ownerId") Integer ownerId,
                                                      @Param("today") LocalDate today);

    /** Prenotazioni CONFIRMED di una séance, da annullare quando la séance viene annullata. */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.course.id = :courseId
              AND r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
            """)
    List<Reservation> findConfirmedByCourse(@Param("courseId") Integer courseId);

    @Query("""
            SELECT COUNT(r) FROM Reservation r
            WHERE r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
              AND r.course.date >= :today
            """)
    long countConfirmedUpcoming(@Param("today") LocalDate today);

    /** Prenotazioni CONFIRMED sulle séance future OPEN (numeratore del tasso di riempimento). */
    @Query("""
            SELECT COUNT(r) FROM Reservation r
            WHERE r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
              AND r.course.courseStatus = org.mns.clubcaninbackend.model.CourseStatus.OPEN
              AND r.course.date >= :today
            """)
    long countConfirmedInOpenUpcoming(@Param("today") LocalDate today);

    /** Storico delle prenotazioni di un cane (tutti gli stati, tutte le date) per la scheda admin. */
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.course c
            JOIN FETCH c.courseType
            JOIN FETCH c.coach
            WHERE r.dog.id = :dogId
            ORDER BY c.date, c.startTime
            """)
    List<Reservation> findByDogIdWithCourse(@Param("dogId") Integer dogId);

    /**
     * Prenotazioni per la lista admin, con cane, proprietario e séance nella stessa query.
     * Ogni filtro è opzionale: se il parametro è null la condizione è sempre vera.
     */
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.dog d
            JOIN FETCH d.owner o
            JOIN FETCH r.course c
            JOIN FETCH c.courseType
            WHERE (:courseId IS NULL OR c.id = :courseId)
              AND (:memberId IS NULL OR o.id = :memberId)
              AND (:status IS NULL OR r.reservationStatus = :status)
            ORDER BY c.date, c.startTime, d.name, d.id
            """)
    List<Reservation> findForAdmin(@Param("courseId") Integer courseId,
                                   @Param("memberId") Integer memberId,
                                   @Param("status") ReservationStatus status);
}
