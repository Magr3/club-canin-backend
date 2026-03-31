package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Member;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberDao extends JpaRepository<Member, Integer> {
}
