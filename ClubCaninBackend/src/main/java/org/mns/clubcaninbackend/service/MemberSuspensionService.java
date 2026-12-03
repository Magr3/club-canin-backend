package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.mns.clubcaninbackend.model.Reservation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Sospensione o ban di un socio: salva lo stato e annulla le sue prenotazioni future, nella stessa transazione.
 * Altrimenti i suoi posti resterebbero occupati.
 * Scatta solo sul passaggio da ACTIVE: un secondo PUT non rifà niente, e la riattivazione non ripristina le prenotazioni.
 */
@Service
public class MemberSuspensionService {

    private final MemberDao memberDao;
    private final ReservationDao reservationDao;

    public MemberSuspensionService(MemberDao memberDao, ReservationDao reservationDao) {
        this.memberDao = memberDao;
        this.reservationDao = reservationDao;
    }

    /** @return numero di prenotazioni annullate (0 se la cascata non scatta) */
    @Transactional
    public int applyStatusTransition(Member member, MemberStatus previousStatus) {
        memberDao.save(member);

        boolean entersSanction = previousStatus == MemberStatus.ACTIVE
                && member.getMemberStatus() != MemberStatus.ACTIVE;
        if (!entersSanction) {
            return 0;
        }

        List<Reservation> toCancel =
                reservationDao.findUpcomingNonCancelledByOwner(member.getId(), LocalDate.now());
        toCancel.forEach(Reservation::cancel);
        reservationDao.saveAll(toCancel);
        return toCancel.size();
    }
}
