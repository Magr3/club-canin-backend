package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.MessageThread;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MessageThreadDao extends JpaRepository<MessageThread, Integer> {

    /** Le conversazioni di cui l'utente e' partecipante (in posizione low o high). Scoping-per-utente. */
    List<MessageThread> findByUserLow_IdOrUserHigh_Id(Integer lowId, Integer highId);

    /** La conversazione per una coppia in ordine canonico ({@code low.id < high.id}), per il get-or-create. */
    Optional<MessageThread> findByUserLowAndUserHigh(AppUser userLow, AppUser userHigh);
}
