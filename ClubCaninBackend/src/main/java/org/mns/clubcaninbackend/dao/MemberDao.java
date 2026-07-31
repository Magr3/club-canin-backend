package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MemberDao extends JpaRepository<Member, Integer> {

    /** I membres contattabili in rubrica dall'admin: quelli col ruolo MEMBER (esclusi i flaggati admin). */
    List<Member> findByIsAdminFalse();

    /**
     * Conta i membres in un dato stato con una <b>query aggregata</b> ({@code COUNT}), <b>mai</b>
     * caricando la collezione: KPI {@code adherentsActifs} del dashboard admin (ticket 36), invocato
     * con {@link MemberStatus#ACTIVE} — esclude SUSPENDED/BANNED. Vedi il vincolo storico dell'hardening
     * 02: contare senza caricare.
     */
    long countByMemberStatus(MemberStatus memberStatus);
}
