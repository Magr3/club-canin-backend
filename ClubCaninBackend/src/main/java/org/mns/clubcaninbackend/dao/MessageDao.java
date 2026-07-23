package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Message;
import org.mns.clubcaninbackend.model.MessageThread;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MessageDao extends JpaRepository<Message, Integer> {

    /** I messaggi di una conversazione in ordine cronologico crescente (per la vista fil). */
    List<Message> findByThreadOrderBySentAtAsc(MessageThread thread);

    /** L'ultimo messaggio di una conversazione (per {@code lastMessageFromMe} nella lista). */
    Optional<Message> findTopByThreadOrderBySentAtDesc(MessageThread thread);
}
