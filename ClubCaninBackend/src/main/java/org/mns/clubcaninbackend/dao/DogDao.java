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

    /**
     * Tutti i cani per la <b>lista admin</b> ({@code GET /dog/list}, ticket 33), con {@code breed} e
     * {@code owner} caricati in una sola query ({@code JOIN FETCH}, no N+1): la projection
     * {@link org.mns.clubcaninbackend.dto.AdminDogItem} ne legge nome razza e identità proprietario.
     * Ordinati per nome del cane per un output stabile.
     */
    @Query("""
            SELECT d FROM Dog d
            JOIN FETCH d.breed
            JOIN FETCH d.owner
            ORDER BY d.name, d.id
            """)
    List<Dog> findAllForAdmin();

    /**
     * Un cane per la <b>fiche admin</b> ({@code GET /dog/detail/{id}}, ticket 33), con {@code breed} e
     * {@code owner} (con i recapiti) caricati in una sola query ({@code JOIN FETCH}, no N+1). Storico
     * séance e competenze si caricano a parte (query mirate), mai per navigazione lazy.
     */
    @Query("""
            SELECT d FROM Dog d
            JOIN FETCH d.breed
            JOIN FETCH d.owner
            WHERE d.id = :id
            """)
    Optional<Dog> findByIdForAdmin(@Param("id") Integer id);
}
