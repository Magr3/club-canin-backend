package org.mns.clubcaninbackend.service;

import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.model.ReservationStatus;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test (niente Spring, niente DB) della regola di transizione: la cascata scatta solo se lo
 * stato risultante non e ACTIVE, riusa il verbo di dominio {@link Reservation#cancel()}, ed e
 * idempotente. L'atomicita del confine transazionale (rollback del salvataggio se la cascata
 * fallisce) e coperta da un test d'integrazione dedicato ({@code MemberSuspensionAtomicityTest}).
 */
class MemberSuspensionServiceTest {

    private final MemberDao memberDao = mock(MemberDao.class);
    private final ReservationDao reservationDao = mock(ReservationDao.class);
    private final MemberSuspensionService service =
            new MemberSuspensionService(memberDao, reservationDao);

    private Member member(int id, MemberStatus status) {
        Member m = new Member();
        m.setId(id);
        m.setMemberStatus(status);
        return m;
    }

    private Reservation confirmed() {
        Reservation r = new Reservation();
        r.setReservationStatus(ReservationStatus.CONFIRMED);
        return r;
    }

    @Test
    void suspension_saves_member_then_cancels_upcoming_non_cancelled() {
        Member m = member(7, MemberStatus.SUSPENDED);
        Reservation r1 = confirmed();
        Reservation r2 = confirmed();
        when(reservationDao.findUpcomingNonCancelledByOwner(anyInt(), any(LocalDate.class)))
                .thenReturn(List.of(r1, r2));

        int cancelled = service.applyStatusTransition(m, MemberStatus.ACTIVE);

        assertThat(cancelled).isEqualTo(2);
        verify(memberDao).save(m);
        verify(reservationDao).findUpcomingNonCancelledByOwner(eq(7), any(LocalDate.class));
        assertThat(r1.getReservationStatus()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(r2.getReservationStatus()).isEqualTo(ReservationStatus.CANCELLED);
        verify(reservationDao).saveAll(List.of(r1, r2));
    }

    @Test
    void ban_triggers_the_same_cascade_as_suspension() {
        Member m = member(7, MemberStatus.BANNED);
        Reservation r = confirmed();
        when(reservationDao.findUpcomingNonCancelledByOwner(anyInt(), any(LocalDate.class)))
                .thenReturn(List.of(r));

        int cancelled = service.applyStatusTransition(m, MemberStatus.ACTIVE);

        assertThat(cancelled).isEqualTo(1);
        assertThat(r.getReservationStatus()).isEqualTo(ReservationStatus.CANCELLED);
        verify(reservationDao).saveAll(List.of(r));
    }

    @Test
    void active_to_active_saves_member_but_never_cascades() {
        Member m = member(7, MemberStatus.ACTIVE);

        int cancelled = service.applyStatusTransition(m, MemberStatus.ACTIVE);

        assertThat(cancelled).isZero();
        verify(memberDao).save(m);
        verify(reservationDao, never())
                .findUpcomingNonCancelledByOwner(anyInt(), any(LocalDate.class));
        verify(reservationDao, never()).saveAll(any());
    }

    @Test
    void re_suspending_already_suspended_does_not_relaunch_cascade() {
        // La transizione e SUSPENDED -> SUSPENDED (previousStatus != ACTIVE): non e un'entrata in
        // sanzione, la cascata non riparte — nemmeno la query viene eseguita.
        Member m = member(7, MemberStatus.SUSPENDED);

        int cancelled = service.applyStatusTransition(m, MemberStatus.SUSPENDED);

        assertThat(cancelled).isZero();
        verify(memberDao).save(m);
        verify(reservationDao, never())
                .findUpcomingNonCancelledByOwner(anyInt(), any(LocalDate.class));
        verify(reservationDao, never()).saveAll(any());
    }

    @Test
    void reactivation_saves_member_but_never_cascades() {
        // SUSPENDED -> ACTIVE: nessun ripristino, nessuna cascata.
        Member m = member(7, MemberStatus.ACTIVE);

        int cancelled = service.applyStatusTransition(m, MemberStatus.SUSPENDED);

        assertThat(cancelled).isZero();
        verify(memberDao).save(m);
        verify(reservationDao, never())
                .findUpcomingNonCancelledByOwner(anyInt(), any(LocalDate.class));
        verify(reservationDao, never()).saveAll(any());
    }
}
