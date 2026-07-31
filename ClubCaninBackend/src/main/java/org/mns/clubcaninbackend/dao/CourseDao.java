package org.mns.clubcaninbackend.dao;

import jakarta.persistence.LockModeType;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CourseDao extends JpaRepository<Course, Integer> {

    /**
     * Carica il corso con <b>lock pessimistico in scrittura</b> (SELECT ... FOR UPDATE):
     * serializza le prenotazioni concorrenti sulla stessa "riga calda" (la seance) per il
     * tratto conteggio-posti + insert. Vedi la motivazione della scelta del lock in
     * {@link org.mns.clubcaninbackend.service.ReservationService#book}.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Course c WHERE c.id = :id")
    Optional<Course> findByIdForUpdate(@Param("id") Integer id);

    /**
     * Il coach ha almeno una <b>seance non ancora consumata</b> ({@code date >= today}, oggi
     * incluso — stesso confine della cascata del ticket 15)? Guardia della disattivazione: un coach
     * con agenda futura non passa ad {@code INACTIVE} (prima si riassegnano le sue seance). Le
     * seance passate non contano: sono storia, il riferimento al coach resta intatto.
     */
    @Query("SELECT COUNT(c) > 0 FROM Course c WHERE c.coach.id = :coachId AND c.date >= :today")
    boolean existsUpcomingByCoach(@Param("coachId") Integer coachId, @Param("today") LocalDate today);

    /**
     * Le seance <b>non ancora consumate</b> ({@code date >= today}, oggi incluso — stesso confine
     * della cascata del 15 e della guardia {@link #existsUpcomingByCoach}) per il <b>catalogo
     * pubblico</b> ({@code GET /course/catalogue}). Il catalogo e' una superficie da socio, non da
     * gestore: lo storico (séance passate, in ogni stato) e' materia dell'admin ({@code /course/list},
     * ticket 34), non del catalogo. A differenza di {@link #findForAdmin} (nessun filtro data) qui le
     * passate sono <b>escluse</b>: il socio vede solo le séance non ancora passate. Il filtro e' sulla
     * <b>data</b>, non sullo stato — una futura {@code CANCELLED} resta nel catalogo (sara'
     * {@code BookingPolicy} a rifiutarne la prenotazione).
     */
    @Query("SELECT c FROM Course c WHERE c.date >= :today")
    List<Course> findUpcoming(@Param("today") LocalDate today);

    /**
     * Le seance animate dal coach ({@code course.coach == coachId}), ordinate per data/ora
     * crescente: il planning del coach (caso d'uso C2). Scoping server-side dal token (anti-IDOR):
     * un coach vede solo le proprie seance, mai quelle altrui.
     */
    @Query("SELECT c FROM Course c WHERE c.coach.id = :coachId ORDER BY c.date, c.startTime")
    List<Course> findByCoach(@Param("coachId") Integer coachId);

    /**
     * Le seance per la <b>vista di gestione dell'admin</b> ({@code GET /course/list}, ticket 34):
     * <b>tutte</b> le date (no filtro {@code >= today}: l'admin vede anche lo storico, a differenza
     * del catalogo pubblico) con {@code courseType} e {@code coach} caricati nella stessa query
     * ({@code JOIN FETCH}, no N+1). Filtri opzionali, entrambi null-safe: {@code status} (enum reale)
     * e {@code coachId} (per la fiche coach del 37e). L'occupazione ({@code confirmedCount}) viene
     * dalla query aggregata condivisa {@link ReservationDao#countConfirmedByCourse}, non da qui.
     *
     * <p>Ordine <b>decrescente</b> per data/ora (le seance appena passate e le prossime in cima): e'
     * una vista di gestione con storico, «guarda indietro». Direzione opposta a {@link #findByCoach}
     * ({@code /course/mine}), che ordina ascendente perche' e' un planning che «guarda avanti» —
     * direzioni diverse per scopi diversi, non incoerenza.
     */
    @Query("""
            SELECT c FROM Course c
            JOIN FETCH c.courseType
            JOIN FETCH c.coach
            WHERE (:status IS NULL OR c.courseStatus = :status)
              AND (:coachId IS NULL OR c.coach.id = :coachId)
            ORDER BY c.date DESC, c.startTime DESC
            """)
    List<Course> findForAdmin(@Param("status") CourseStatus status,
                              @Param("coachId") Integer coachId);

    /**
     * # séance <b>che effettivamente hanno luogo</b> con {@code date} nell'intervallo <b>inclusivo</b>
     * {@code [start, end]}: KPI {@code seancesSemaine} del dashboard admin (ticket 36), invocato coi
     * confini della <b>settimana ISO</b> corrente (lunedì→domenica). Query aggregata ({@code COUNT}), mai
     * una lista. Conta {@code OPEN} + {@code COMPLETED} ed <b>esclude {@code CANCELLED}</b>: una séance
     * annullata non ha luogo (nessuno la anima, la cascata del 15/30 ha già liberato i posti), contarla
     * gonfierebbe il numero con un evento che non accade. Esclusione coerente con gli altri KPI, che già
     * filtrano per stato ({@code reservationsAVenir} solo CONFIRMED, {@code tauxRemplissage} solo OPEN).
     */
    @Query("""
            SELECT COUNT(c) FROM Course c
            WHERE c.date BETWEEN :start AND :end
              AND c.courseStatus <> org.mns.clubcaninbackend.model.CourseStatus.CANCELLED
            """)
    long countNonCancelledByDateBetween(@Param("start") LocalDate start, @Param("end") LocalDate end);

    /**
     * <b>Denominatore</b> del {@code tauxRemplissage} (ticket 36): capacità totale ({@code Σ
     * maxParticipants}) sullo scope <b>séance future {@code OPEN}</b> ({@code date >= today} e
     * {@code courseStatus = OPEN}) — le iscrizioni aperte, dove il «riempimento» ha senso. Il numeratore
     * è {@link ReservationDao#countConfirmedInOpenUpcoming}. {@code COALESCE(..., 0)}: nessuna séance in
     * scope → {@code 0}, così il controller evita la divisione per zero senza gestire un {@code null}.
     */
    @Query("""
            SELECT COALESCE(SUM(c.maxParticipants), 0) FROM Course c
            WHERE c.courseStatus = org.mns.clubcaninbackend.model.CourseStatus.OPEN
              AND c.date >= :today
            """)
    long sumMaxParticipantsOpenUpcoming(@Param("today") LocalDate today);
}
