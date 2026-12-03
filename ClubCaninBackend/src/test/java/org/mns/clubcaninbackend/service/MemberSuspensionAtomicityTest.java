package org.mns.clubcaninbackend.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Se l'annullamento delle prenotazioni fallisce, anche la sospensione del socio deve essere annullata (rollback).
 * Il test non è @Transactional: i dati devono essere salvati davvero per vedere il rollback.
 * Faccio fallire reservationDao.saveAll con un mock.
 */
@SpringBootTest
@ActiveProfiles("test")
class MemberSuspensionAtomicityTest {

    @Autowired MemberSuspensionService service;
    @Autowired MemberDao memberDao;

    @MockitoBean ReservationDao reservationDao;

    private Integer memberId;

    @AfterEach
    void cleanUp() {
        if (memberId != null) {
            memberDao.deleteById(memberId);
        }
    }

    @Test
    void member_status_is_rolled_back_when_cascade_fails() {
        Member member = new Member();
        member.setFirstName("Marie");
        member.setLastName("Curie");
        member.setEmail("atomic@club.fr");
        member.setPassword("password123");
        member.setRegistrationDate(LocalDate.now());
        member.setIsAdmin(false);
        member.setMemberStatus(MemberStatus.ACTIVE);
        memberId = memberDao.save(member).getId();

        when(reservationDao.saveAll(any())).thenThrow(new RuntimeException("cascata fallita"));

        member.setMemberStatus(MemberStatus.SUSPENDED);
        assertThatThrownBy(() -> service.applyStatusTransition(member, MemberStatus.ACTIVE))
                .isInstanceOf(RuntimeException.class);

        // Il socio è rimasto ACTIVE.
        assertThat(memberDao.findById(memberId).orElseThrow().getMemberStatus())
                .isEqualTo(MemberStatus.ACTIVE);
    }
}
