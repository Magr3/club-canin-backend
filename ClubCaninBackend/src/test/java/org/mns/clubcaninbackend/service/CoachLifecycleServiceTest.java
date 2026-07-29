package org.mns.clubcaninbackend.service;

import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.CoachStatus;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test (niente Spring, niente DB) delle due regole del ciclo di vita del coach:
 * la disattivazione scatta solo sulla transizione {@code ACTIVE -> INACTIVE} ed e' bloccata (409)
 * se restano seance a venir; la guardia di assegnabilita' rifiuta (422) un coach {@code INACTIVE}.
 */
class CoachLifecycleServiceTest {

    private final CoachDao coachDao = mock(CoachDao.class);
    private final CourseDao courseDao = mock(CourseDao.class);
    private final CoachLifecycleService service = new CoachLifecycleService(coachDao, courseDao);

    private Coach coach(int id, CoachStatus status) {
        Coach c = new Coach();
        c.setId(id);
        c.setStatus(status);
        return c;
    }

    // ---- transizione: disattivazione ----

    @Test
    void deactivation_with_upcoming_sessions_is_rejected_409_and_never_saves() {
        Coach c = coach(7, CoachStatus.INACTIVE);
        when(courseDao.existsUpcomingByCoach(eq(7), any(LocalDate.class))).thenReturn(true);

        CoachLifecycleException ex = catchThrowableOfType(
                () -> service.applyStatusTransition(c, CoachStatus.ACTIVE),
                CoachLifecycleException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ex.getMessage()).contains("#7").contains("séances à venir");
        verify(coachDao, never()).save(any());
    }

    @Test
    void deactivation_without_upcoming_sessions_saves() {
        Coach c = coach(7, CoachStatus.INACTIVE);
        when(courseDao.existsUpcomingByCoach(eq(7), any(LocalDate.class))).thenReturn(false);

        service.applyStatusTransition(c, CoachStatus.ACTIVE);

        verify(courseDao).existsUpcomingByCoach(eq(7), any(LocalDate.class));
        verify(coachDao).save(c);
    }

    @Test
    void re_deactivating_already_inactive_is_idempotent_no_query() {
        // INACTIVE -> INACTIVE (previousStatus != ACTIVE): non e' una disattivazione, nessuna query.
        Coach c = coach(7, CoachStatus.INACTIVE);

        service.applyStatusTransition(c, CoachStatus.INACTIVE);

        verify(coachDao).save(c);
        verify(courseDao, never()).existsUpcomingByCoach(anyInt(), any(LocalDate.class));
    }

    @Test
    void reactivation_saves_without_guard() {
        // INACTIVE -> ACTIVE: nessuna guardia, il coach torna assegnabile.
        Coach c = coach(7, CoachStatus.ACTIVE);

        service.applyStatusTransition(c, CoachStatus.INACTIVE);

        verify(coachDao).save(c);
        verify(courseDao, never()).existsUpcomingByCoach(anyInt(), any(LocalDate.class));
    }

    @Test
    void active_to_active_saves_without_guard() {
        Coach c = coach(7, CoachStatus.ACTIVE);

        service.applyStatusTransition(c, CoachStatus.ACTIVE);

        verify(coachDao).save(c);
        verify(courseDao, never()).existsUpcomingByCoach(anyInt(), any(LocalDate.class));
    }

    // ---- guardia di assegnabilita' ----

    @Test
    void assigning_an_inactive_coach_is_rejected_422() {
        when(coachDao.findById(7)).thenReturn(Optional.of(coach(7, CoachStatus.INACTIVE)));

        CoachLifecycleException ex = catchThrowableOfType(
                () -> service.assertAssignable(7), CoachLifecycleException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(ex.getMessage()).contains("non assignable");
    }

    @Test
    void assigning_an_active_coach_is_allowed() {
        when(coachDao.findById(7)).thenReturn(Optional.of(coach(7, CoachStatus.ACTIVE)));

        service.assertAssignable(7); // nessuna eccezione
    }

    @Test
    void assignability_of_null_or_unknown_coach_is_a_no_op() {
        // id nullo: non tocca il DAO (la @NotNull sul campo coach fa il suo lavoro a monte).
        service.assertAssignable(null);
        verify(coachDao, never()).findById(anyInt());

        // id inesistente: nessuna eccezione qui (l'eventuale violazione di FK e' competenza altrui).
        when(coachDao.findById(99)).thenReturn(Optional.empty());
        assertThatCode(() -> service.assertAssignable(99)).doesNotThrowAnyException();
    }
}
