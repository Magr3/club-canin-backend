package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Coach;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoachDao extends JpaRepository<Coach, Integer> {
}
