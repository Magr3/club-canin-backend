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
 * Regola di dominio della sospensione/bannissement di un membre: persiste la transizione di stato
 * e, se e una vera <b>entrata in sanzione</b> (da ACTIVE verso SUSPENDED/BANNED), annulla <b>a
 * cascata</b> tutte le sue prenotazioni <b>non ancora consumate</b> ({@code course.date >= oggi},
 * oggi incluso) non gia annullate — nella <b>stessa transazione</b> del salvataggio.
 *
 * <p><b>Perche a cascata, per costruzione.</b> Un membre sospeso/bannito non partecipa (o non si
 * autentica piu, ticket 11), ma le sue prenotazioni CONFIRMED continuerebbero a occupare posti che
 * non usera: {@code freePlaces = maxParticipants - COUNT(CONFIRMED)} li conterebbe come pieni.
 * Annullare i posti alla transizione rende {@code freePlaces} corretto <b>senza toccare la logica
 * di conteggio</b> — l'invariante e vera in ogni lettura perche cambia lo <b>stato</b>, non la
 * query. Lasciare l'annullamento volontario al sanzionato non chiuderebbe il buco (chi vuole
 * nuocere non annulla).
 *
 * <p><b>Idempotente.</b> Un secondo PUT su un membre gia non-ACTIVE non e una transizione da ACTIVE
 * → la cascata non riparte (no-op). <b>Riattivazione</b> ({@code -> ACTIVE}): nessun ripristino (non
 * e un'entrata in sanzione); il membre riprenota se c'e posto (soft-cancel: la chiave
 * {@code (course, dog)} si riusa).
 *
 * <p>La cascata vive qui, nel dominio: l'unico punto di transizione ({@code PUT /member/{id}}) vi
 * delega. Un futuro endpoint dedicato ({@code POST /member/{id}/suspend}) dovra ripassare da qui.
 */
@Service
public class MemberSuspensionService {

    private final MemberDao memberDao;
    private final ReservationDao reservationDao;

    public MemberSuspensionService(MemberDao memberDao, ReservationDao reservationDao) {
        this.memberDao = memberDao;
        this.reservationDao = reservationDao;
    }

    /**
     * Applica la transizione: salva il {@code member} gia portato al nuovo stato e, se e una vera
     * <b>entrata in sanzione</b> ({@code previousStatus == ACTIVE} e nuovo stato SUSPENDED/BANNED),
     * annulla a cascata le sue prenotazioni non consumate non annullate. Atomico: salvataggio e
     * cascata commitano o rollbackano insieme.
     *
     * <p>La cascata scatta sulla <b>transizione</b>, non sullo stato finale: un membre gia non-ACTIVE
     * ({@code previousStatus != ACTIVE}) non la rilancia — un secondo PUT su un sospeso, o un
     * SUSPENDED→BANNED, e un no-op (le sue prenotazioni sono gia annullate). Anche la riattivazione
     * ({@code -> ACTIVE}) non rientra: nessun ripristino.
     *
     * @return il numero di prenotazioni annullate da questa transizione; {@code 0} quando la cascata
     *         non scatta (aggiornamento anagrafico, re-PUT su gia sospeso, riattivazione), cosi il
     *         chiamante puo dire all'admin quanti posti ha liberato.
     */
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
