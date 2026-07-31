package org.mns.clubcaninbackend.dto;

/**
 * I <b>KPI</b> del dashboard admin (maquette {@code 01_dashboard_admin}, ticket 36). Ogni contatore
 * nasce da una <b>query aggregata</b> ({@code COUNT}/{@code SUM} a livello DB), <b>mai</b> da un
 * {@code findAll().size()} né da liste in memoria — è il punto tecnico del ticket («contare senza
 * caricare», richiamo dell'hardening 02 che aveva rimosso gli stessi contatori proprio perché
 * facevano {@code findAll()}).
 *
 * <p>Sono inclusi <b>solo</b> i contatori con una regola di dominio reale dietro. Gli «alert» della
 * maquette (séance sous seuil, sans coach, réservations en attente, inscriptions à vérifier, activité
 * récente) sono <b>esclusi</b>: non hanno backend rappresentabile — {@code minParticipants} è ignorato
 * da {@code BookingPolicy} (D7), {@code Course.coach} è {@code NOT NULL} (D8), non esiste stato pending
 * né activity-log. Non si inventano regole per riempire una maquette.
 *
 * <ul>
 *   <li>{@code adherentsActifs} — # membres {@code ACTIVE} (esclude SUSPENDED/BANNED).</li>
 *   <li>{@code chiensInscrits} — # cani totali.</li>
 *   <li>{@code seancesSemaine} — # séance nella <b>settimana ISO</b> corrente (lunedì→domenica, giorni
 *       già passati inclusi: è un consuntivo «cette semaine», non «à venir»). Esclude le
 *       {@code CANCELLED} (non hanno luogo), come gli altri KPI filtrano per stato.</li>
 *   <li>{@code tauxRemplissage} — frazione {@code 0..1} di riempimento sullo scope <b>séance future
 *       {@code OPEN}</b>: {@code #CONFIRMED / Σ maxParticipants} su quelle séance. Il FE formatta
 *       «74%». Denominatore 0 (nessuna séance in scope) → {@code 0} (nessuna divisione per zero).</li>
 *   <li>{@code reservationsAVenir} — # prenotazioni {@code CONFIRMED} su séance {@code date >= oggi}.</li>
 * </ul>
 */
public record AdminStats(
        long adherentsActifs,
        long chiensInscrits,
        long seancesSemaine,
        double tauxRemplissage,
        long reservationsAVenir
) {
}
