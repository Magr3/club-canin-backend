package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationDao extends JpaRepository<Reservation, Reservation.Key> {
}
