package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Message;
import org.mns.clubcaninbackend.model.MessageThread;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MessageDao extends JpaRepository<Message, Integer> {

    /**
     * Messaggi di una conversazione in ordine di inserimento.
     * Ordino per id e non per sentAt: due messaggi possono avere lo stesso timestamp, l'id invece è sempre crescente.
     */
    List<Message> findByThreadOrderByIdAsc(MessageThread thread);

    Optional<Message> findTopByThreadOrderByIdDesc(MessageThread thread);
}
