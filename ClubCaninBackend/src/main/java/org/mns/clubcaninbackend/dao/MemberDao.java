package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Member;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MemberDao extends JpaRepository<Member, Integer> {

    /** I membres contattabili in rubrica dall'admin: quelli col ruolo MEMBER (esclusi i flaggati admin). */
    List<Member> findByIsAdminFalse();
}
