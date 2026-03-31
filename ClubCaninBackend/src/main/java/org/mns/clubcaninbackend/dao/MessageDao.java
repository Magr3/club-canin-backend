package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageDao extends JpaRepository<Message, Integer> {
}
