package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Coach;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CoachDao extends JpaRepository<Coach, Integer> {

    /** I coach contattabili in rubrica: quelli col ruolo COACH (esclusi i coach flaggati admin). */
    List<Coach> findByIsAdminFalse();
}
