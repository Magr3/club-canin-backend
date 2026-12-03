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

/** KPI della dashboard admin. Ogni numero è una query di conteggio (COUNT/SUM), mai una lista caricata in memoria. */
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
     * seancesSemaine: settimana ISO corrente (lun-dom), séance annullate escluse.
     * tauxRemplissage: riempimento tra 0 e 1 delle séance future OPEN (0 se non ce ne sono, così niente divisione per zero).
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
