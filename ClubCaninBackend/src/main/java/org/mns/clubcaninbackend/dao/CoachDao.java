package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Coach;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CoachDao extends JpaRepository<Coach, Integer> {

    /** Coach che compaiono in rubrica (esclusi quelli che sono anche admin). */
    List<Coach> findByIsAdminFalse();
}
