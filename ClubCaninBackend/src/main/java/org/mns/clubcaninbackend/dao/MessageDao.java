package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Message;
import org.mns.clubcaninbackend.model.MessageThread;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MessageDao extends JpaRepository<Message, Integer> {

    /**
     * I messaggi di una conversazione in ordine d'inserimento (per la vista fil). L'ordine e' per
     * <b>id</b>, non per {@code sentAt}: l'IDENTITY e' monotono e unico, mentre l'orologio ha una
     * risoluzione finita (~0,5 ms su Windows) e due messaggi nello stesso scatto darebbero un
     * {@code ORDER BY} a chiavi uguali, cioe' ordine indefinito.
     */
    List<Message> findByThreadOrderByIdAsc(MessageThread thread);

    /** L'ultimo messaggio di una conversazione (per {@code lastMessageFromMe} nella lista). */
    Optional<Message> findTopByThreadOrderByIdDesc(MessageThread thread);
}
