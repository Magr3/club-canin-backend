package org.mns.clubcaninbackend.dao;

import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.model.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ReservationDao extends JpaRepository<Reservation, Reservation.Key> {

    /**
     * Conta le prenotazioni CONFIRMED per corso in una sola query aggregata (no N+1):
     * base per calcolare i posti liberi del catalogo. I corsi senza CONFIRMED non compaiono.
     */
    @Query("""
            SELECT r.course.id AS courseId, COUNT(r) AS confirmedCount
            FROM Reservation r
            WHERE r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
            GROUP BY r.course.id
            """)
    List<CourseConfirmedCount> countConfirmedByCourse();

    /**
     * Conta le prenotazioni in un dato stato per un singolo corso. Chiamata sotto lock
     * pessimistico sul corso per decidere i posti disponibili senza rischio di overbooking.
     */
    @Query("""
            SELECT COUNT(r) FROM Reservation r
            WHERE r.course.id = :courseId AND r.reservationStatus = :status
            """)
    long countByCourseAndStatus(@Param("courseId") Integer courseId,
                                @Param("status") ReservationStatus status);

    /**
     * Le prenotazioni del proprietario (dal token) — <b>tutti gli stati</b> (CONFIRMED/CANCELLED),
     * ordinate per data/ora del corso. Base per recap (05b), lista di annullamento (06b), dashboard (07).
     */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.dog.owner.id = :ownerId
            ORDER BY r.course.date, r.course.startTime
            """)
    List<Reservation> findByOwner(@Param("ownerId") Integer ownerId);

    /**
     * Le sole prossime prenotazioni del proprietario per il dashboard (07a): future
     * ({@code course.date >= today}) e <b>CONFIRMED</b>, ordinate per data/ora crescente.
     * Sottoinsieme filtrato di {@link #findByOwner}: le annullate e le passate non compaiono.
     */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.dog.owner.id = :ownerId
              AND r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
              AND r.course.date >= :today
            ORDER BY r.course.date, r.course.startTime
            """)
    List<Reservation> findUpcomingByOwner(@Param("ownerId") Integer ownerId,
                                          @Param("today") LocalDate today);

    /**
     * I <b>membres dei corsi di un coach</b>: i proprietari (distinti) dei cani iscritti — con
     * prenotazione <b>non annullata</b> — ai corsi tenuti dal coach. Base della rubrica del coach,
     * ristretta per <b>minimisation des donnees (RGPD)</b>: un coach contatta i propri allievi,
     * non l'intero club. Le prenotazioni {@code CANCELLED} non contano (l'allievo se n'e' andato).
     */
    @Query("""
            SELECT DISTINCT r.dog.owner FROM Reservation r
            WHERE r.course.coach.id = :coachId
              AND r.reservationStatus <> org.mns.clubcaninbackend.model.ReservationStatus.CANCELLED
            """)
    List<Member> findDistinctOwnersByCoach(@Param("coachId") Integer coachId);

    /**
     * Vero se il cane {@code dogId} ha <b>effettivamente partecipato</b> ad almeno una séance del coach
     * {@code coachId}: esiste una prenotazione <b>non annullata</b> ({@code <> CANCELLED}) su una
     * {@code Course} con {@code course.coach == coach}. È la <b>verifica di partecipazione</b> che
     * autorizza il coach a validare una competenza di quel cane (ticket 20): un coach valida solo cani
     * che ha istruito, mai di séance altrui. Stessa nozione di partecipazione dei participants (19).
     */
    @Query("""
            SELECT (COUNT(r) > 0) FROM Reservation r
            WHERE r.dog.id = :dogId
              AND r.course.coach.id = :coachId
              AND r.reservationStatus <> org.mns.clubcaninbackend.model.ReservationStatus.CANCELLED
            """)
    boolean existsNonCancelledByDogAndCoach(@Param("dogId") Integer dogId,
                                            @Param("coachId") Integer coachId);

    /**
     * I partecipanti <b>CONFIRMED</b> di una séance, con cane + proprietario + razza caricati in una
     * sola query ({@code JOIN FETCH}, no N+1): base della scheda séance del coach (ticket 19). Le
     * {@code CANCELLED} non compaiono (il posto è stato liberato). Ordinate per nome del cane per un
     * output stabile.
     */
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.dog d
            JOIN FETCH d.owner
            JOIN FETCH d.breed
            WHERE r.course.id = :courseId
              AND r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
            ORDER BY d.name, d.id
            """)
    List<Reservation> findConfirmedParticipants(@Param("courseId") Integer courseId);

    /**
     * Le prenotazioni <b>non ancora consumate</b> ({@code course.date >= today}, oggi incluso) e
     * <b>non annullate</b> di un proprietario: bersaglio della cascata di annullamento alla
     * sospensione/bannissement del membre. Stesso confine data di {@link #findUpcomingByOwner}, ma
     * con {@code <> CANCELLED} invece del solo {@code CONFIRMED} — robusto a eventuali stati futuri
     * (oggi i due predicati coincidono, essendo CONFIRMED/CANCELLED i soli stati). Le sessioni
     * passate ({@code course.date < today}) restano intatte: sono storia, il posto e gia consumato.
     */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.dog.owner.id = :ownerId
              AND r.course.date >= :today
              AND r.reservationStatus <> org.mns.clubcaninbackend.model.ReservationStatus.CANCELLED
            """)
    List<Reservation> findUpcomingNonCancelledByOwner(@Param("ownerId") Integer ownerId,
                                                      @Param("today") LocalDate today);

    /**
     * Le prenotazioni <b>CONFIRMED</b> di una seance ({@code courseId}): bersaglio della cascata di
     * annullamento all'annullamento della seance (duale, lato séance, del 15). Query snella, senza il
     * {@code JOIN FETCH} cane/proprietario di {@link #findConfirmedParticipants}: qui servono solo le
     * entita da portare a {@code CANCELLED} via {@link Reservation#cancel()}, non il grafo dei
     * partecipanti. Le {@code CANCELLED} sono gia annullate e restano fuori (la cascata e idempotente).
     */
    @Query("""
            SELECT r FROM Reservation r
            WHERE r.course.id = :courseId
              AND r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
            """)
    List<Reservation> findConfirmedByCourse(@Param("courseId") Integer courseId);

    /**
     * KPI {@code reservationsAVenir} del dashboard admin (ticket 36): # prenotazioni <b>CONFIRMED</b> su
     * séance <b>non ancora consumate</b> ({@code course.date >= today}, oggi incluso). Query aggregata
     * ({@code COUNT}), mai una lista. Le {@code CANCELLED} e le passate non contano.
     */
    @Query("""
            SELECT COUNT(r) FROM Reservation r
            WHERE r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
              AND r.course.date >= :today
            """)
    long countConfirmedUpcoming(@Param("today") LocalDate today);

    /**
     * <b>Numeratore</b> del {@code tauxRemplissage} (ticket 36): # prenotazioni <b>CONFIRMED</b> sullo
     * scope <b>séance future {@code OPEN}</b> ({@code course.date >= today} e
     * {@code course.courseStatus = OPEN}) — stesso perimetro del denominatore
     * {@link CourseDao#sumMaxParticipantsOpenUpcoming}. Sottoinsieme di {@link #countConfirmedUpcoming}
     * ristretto alle sole séance {@code OPEN} (esclude COMPLETED/CANCELLED future). Query aggregata,
     * mai una lista.
     */
    @Query("""
            SELECT COUNT(r) FROM Reservation r
            WHERE r.reservationStatus = org.mns.clubcaninbackend.model.ReservationStatus.CONFIRMED
              AND r.course.courseStatus = org.mns.clubcaninbackend.model.CourseStatus.OPEN
              AND r.course.date >= :today
            """)
    long countConfirmedInOpenUpcoming(@Param("today") LocalDate today);

    /**
     * L'<b>historique des cours</b> di un cane per la fiche admin (ticket 33): le sue prenotazioni con
     * séance + tipo + coach caricati in una sola query ({@code JOIN FETCH}, no N+1). <b>Tutti gli
     * stati e ogni data</b> (passate e future): è la storia completa delle iscrizioni del cane, non un
     * consuntivo di presenze — la projection espone lo stato della <b>séance</b>
     * ({@code courseStatus}), non quello della prenotazione. Ordinate per data/ora della séance.
     */
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.course c
            JOIN FETCH c.courseType
            JOIN FETCH c.coach
            WHERE r.dog.id = :dogId
            ORDER BY c.date, c.startTime
            """)
    List<Reservation> findByDogIdWithCourse(@Param("dogId") Integer dogId);

    /**
     * La <b>lista prenotazioni per l'admin</b> ({@code GET /reservation/list}, ticket 35), con cane +
     * proprietario + séance + tipo caricati in una sola query ({@code JOIN FETCH}, no N+1): la
     * projection {@link org.mns.clubcaninbackend.dto.AdminReservationItem} ne legge identità del
     * proprietario, nome/età del cane e id/tipo/data della séance. <b>Tutti gli stati e ogni data</b>
     * (la label «Terminée» è derivata lato FE da {@code course.date}). I tre filtri sono
     * <b>opzionali e combinabili</b>: un parametro {@code null} disattiva il predicato relativo
     * ({@code :param IS NULL OR ...}). {@code memberId} filtra sul proprietario del cane
     * ({@code dog.owner}, cui la prenotazione appartiene). Ordine per data/ora della séance poi nome
     * del cane — output stabile.
     */
    @Query("""
            SELECT r FROM Reservation r
            JOIN FETCH r.dog d
            JOIN FETCH d.owner o
            JOIN FETCH r.course c
            JOIN FETCH c.courseType
            WHERE (:courseId IS NULL OR c.id = :courseId)
              AND (:memberId IS NULL OR o.id = :memberId)
              AND (:status IS NULL OR r.reservationStatus = :status)
            ORDER BY c.date, c.startTime, d.name, d.id
            """)
    List<Reservation> findForAdmin(@Param("courseId") Integer courseId,
                                   @Param("memberId") Integer memberId,
                                   @Param("status") ReservationStatus status);
}
