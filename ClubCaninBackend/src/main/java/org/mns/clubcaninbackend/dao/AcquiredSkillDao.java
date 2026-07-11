package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcquiredSkillDao extends JpaRepository<AcquiredSkill, AcquiredSkill.Key> {
}
