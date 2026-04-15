package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Skill;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillDao extends JpaRepository<Skill, Integer> {
}
