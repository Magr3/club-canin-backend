package org.mns.clubcaninbackend.dao;

import jakarta.persistence.LockModeType;
import org.mns.clubcaninbackend.model.Course;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
