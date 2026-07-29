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
 * Prova <b>comportamentale</b> dell'atomicita dichiarata dal ticket 15: se la cascata fallisce, la
 * transizione di stato del membre <b>non</b> resta persistita (rollback dell'intera transazione).
 *
 * <p>Non e {@code @Transactional}: la persistenza deve committare davvero, cosi il rollback del
 * confine {@code @Transactional} del service e osservabile in una lettura successiva. La cascata e
 * costretta a fallire mockando {@link ReservationDao#saveAll} perche lanci — il {@code save} del
 * membre, gia avvenuto nella stessa transazione, dev'essere annullato con essa.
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

        // La cascata (saveAll delle prenotazioni annullate) esplode nel mezzo della transazione.
        when(reservationDao.saveAll(any())).thenThrow(new RuntimeException("cascata fallita"));

        member.setMemberStatus(MemberStatus.SUSPENDED);
        assertThatThrownBy(() -> service.applyStatusTransition(member, MemberStatus.ACTIVE))
                .isInstanceOf(RuntimeException.class);

        // Il save del membre, avvenuto prima del fallimento, e stato annullato: resta ACTIVE.
        assertThat(memberDao.findById(memberId).orElseThrow().getMemberStatus())
                .isEqualTo(MemberStatus.ACTIVE);
    }
}
