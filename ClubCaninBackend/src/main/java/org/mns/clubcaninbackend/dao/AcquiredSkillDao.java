package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Set;

public interface AcquiredSkillDao extends JpaRepository<AcquiredSkill, AcquiredSkill.Key> {

    /** Gli id delle Skill effettivamente acquisite da un cane: usati per verificare i requiredSkills del corso. */
    @Query("SELECT a.skill.id FROM AcquiredSkill a WHERE a.dog.id = :dogId")
    Set<Integer> findSkillIdsByDog(@Param("dogId") Integer dogId);
}
