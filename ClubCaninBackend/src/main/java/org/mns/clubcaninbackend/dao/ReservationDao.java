package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ReservationDao extends JpaRepository<Reservation, Reservation.Key> {

    /**
     * Conta le prenotazioni CONFIRMED per corso in una sola query aggregata (no N+1):
     * base per calcolare i posti liberi del catalogo. I corsi senza CONFIRMED non compaiono.
     */
    @Query("""
            SELECT r.course.id AS courseId, COUNT(r) AS confirmedCount
            FROM Reservation r
            WHERE r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
            GROUP BY r.course.id
            """)
    List<CourseConfirmedCount> countConfirmedByCourse();
}
