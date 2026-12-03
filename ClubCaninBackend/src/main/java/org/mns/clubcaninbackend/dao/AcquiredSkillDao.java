package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface AcquiredSkillDao extends JpaRepository<AcquiredSkill, AcquiredSkill.Key> {

    /** Id delle skill già acquisite dal cane, per controllare i requiredSkills del corso. */
    @Query("SELECT a.skill.id FROM AcquiredSkill a WHERE a.dog.id = :dogId")
    Set<Integer> findSkillIdsByDog(@Param("dogId") Integer dogId);

    /** Competenze di più cani in una sola query (JOIN FETCH). Da chiamare con una lista non vuota. */
    @Query("""
            SELECT a FROM AcquiredSkill a
            JOIN FETCH a.skill
            WHERE a.dog.id IN :dogIds
            """)
    List<AcquiredSkill> findByDogIdIn(@Param("dogIds") Collection<Integer> dogIds);

    /** Competenze di un cane per la scheda admin, con la skill caricata nella stessa query. */
    @Query("""
            SELECT a FROM AcquiredSkill a
            JOIN FETCH a.skill
            WHERE a.dog.id = :dogId
            """)
    List<AcquiredSkill> findByDogIdWithSkill(@Param("dogId") Integer dogId);
}
