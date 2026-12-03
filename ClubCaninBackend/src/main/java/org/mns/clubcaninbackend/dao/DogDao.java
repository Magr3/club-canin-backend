package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DogDao extends JpaRepository<Dog, Integer> {

    List<Dog> findByOwner(Member owner);

    /** Tutti i cani per la lista admin, con razza e proprietario nella stessa query, ordinati per nome. */
    @Query("""
            SELECT d FROM Dog d
            JOIN FETCH d.breed
            JOIN FETCH d.owner
            ORDER BY d.name, d.id
            """)
    List<Dog> findAllForAdmin();

    /** Un cane con razza e proprietario per la scheda admin. Storico e competenze si caricano a parte. */
    @Query("""
            SELECT d FROM Dog d
            JOIN FETCH d.breed
            JOIN FETCH d.owner
            WHERE d.id = :id
            """)
    Optional<Dog> findByIdForAdmin(@Param("id") Integer id);
}
