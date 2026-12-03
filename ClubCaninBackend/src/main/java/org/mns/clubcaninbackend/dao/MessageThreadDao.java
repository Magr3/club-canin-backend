package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.MessageThread;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MessageThreadDao extends JpaRepository<MessageThread, Integer> {

    /** Conversazioni in cui l'utente è uno dei due partecipanti. */
    List<MessageThread> findByUserLow_IdOrUserHigh_Id(Integer lowId, Integer highId);

    /** Conversazione tra due utenti, con sempre l'id più piccolo in userLow. */
    Optional<MessageThread> findByUserLowAndUserHigh(AppUser userLow, AppUser userHigh);
}
