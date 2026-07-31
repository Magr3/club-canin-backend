package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface AcquiredSkillDao extends JpaRepository<AcquiredSkill, AcquiredSkill.Key> {

    /** Gli id delle Skill effettivamente acquisite da un cane: usati per verificare i requiredSkills del corso. */
    @Query("SELECT a.skill.id FROM AcquiredSkill a WHERE a.dog.id = :dogId")
    Set<Integer> findSkillIdsByDog(@Param("dogId") Integer dogId);

    /**
     * Le competenze acquisite di <b>più cani in una sola query</b> ({@code JOIN FETCH} sulla Skill,
     * no N+1): base della scheda séance del coach (ticket 19), per elencare {@code {skillId, name}}
     * di ogni partecipante. Il chiamante raggruppa per id-cane (dalla chiave embedded, senza
     * caricare il cane). Da invocare solo con {@code dogIds} non vuoto.
     */
    @Query("""
            SELECT a FROM AcquiredSkill a
            JOIN FETCH a.skill
            WHERE a.dog.id IN :dogIds
            """)
    List<AcquiredSkill> findByDogIdIn(@Param("dogIds") Collection<Integer> dogIds);

    /**
     * Le competenze acquisite di <b>un</b> cane per la fiche admin (ticket 33), con la {@code Skill}
     * caricata in una sola query ({@code JOIN FETCH}, no N+1): la projection ne espone
     * {@code {skillId, name, acquisitionDate}}. Ristretta al singolo cane, a differenza di
     * {@link #findByDogIdIn} (scheda séance del coach, multi-cane).
     */
    @Query("""
            SELECT a FROM AcquiredSkill a
            JOIN FETCH a.skill
            WHERE a.dog.id = :dogId
            """)
    List<AcquiredSkill> findByDogIdWithSkill(@Param("dogId") Integer dogId);
}
