package org.mns.clubcaninbackend.controller;

import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.DogDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.dto.AdminStats;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Feed dati dei <b>KPI</b> del dashboard admin (maquette {@code 01_dashboard_admin}, ticket 36).
 * Ogni contatore è calcolato con una <b>query aggregata</b> ({@code COUNT}/{@code SUM} a livello DB),
 * <b>mai</b> caricando liste: gli stessi contatori erano stati rimossi nell'hardening 02 perché
 * facevano {@code findAll().size()}. Qui sono rifatti «contando senza caricare».
 *
 * <p>Solo i 5 KPI con una regola di dominio dietro (vedi {@link AdminStats}); gli «alert» e l'«activité
 * récente» della maquette non hanno backend rappresentabile e restano fuori (non si inventano regole).
 */
@RestController
@CrossOrigin
public class AdminStatsController {

    protected MemberDao memberDao;
    protected DogDao dogDao;
    protected CourseDao courseDao;
    protected ReservationDao reservationDao;

    @Autowired
    public AdminStatsController(MemberDao memberDao, DogDao dogDao,
                                CourseDao courseDao, ReservationDao reservationDao) {
        this.memberDao = memberDao;
        this.dogDao = dogDao;
        this.courseDao = courseDao;
        this.reservationDao = reservationDao;
    }

    /**
     * I 5 KPI del dashboard admin, ciascuno da una query aggregata dedicata. {@code seancesSemaine}
     * usa i confini della <b>settimana ISO</b> corrente (lunedì→domenica) — consuntivo di calendario,
     * i giorni già passati della settimana sono inclusi, le séance {@code CANCELLED} escluse (non hanno
     * luogo). {@code tauxRemplissage} è la frazione
     * {@code 0..1} di riempimento sulle séance future {@code OPEN}; denominatore 0 → {@code 0} (nessuna
     * divisione per zero). Il FE (37b) formatta i valori (percentuale, etichette).
     */
    @GetMapping("/admin/stats")
    @IsAdmin
    public AdminStats stats() {
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        LocalDate weekEnd = weekStart.plusDays(6);

        long confirmedInScope = reservationDao.countConfirmedInOpenUpcoming(today);
        long capacityInScope = courseDao.sumMaxParticipantsOpenUpcoming(today);
        double tauxRemplissage = capacityInScope == 0
                ? 0.0
                : (double) confirmedInScope / capacityInScope;

        return new AdminStats(
                memberDao.countByMemberStatus(MemberStatus.ACTIVE),
                dogDao.count(),
                courseDao.countNonCancelledByDateBetween(weekStart, weekEnd),
                tauxRemplissage,
                reservationDao.countConfirmedUpcoming(today)
        );
    }
}
