package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MemberDao extends JpaRepository<Member, Integer> {

    /** Soci che compaiono in rubrica per l'admin. */
    List<Member> findByIsAdminFalse();

    long countByMemberStatus(MemberStatus memberStatus);
}
