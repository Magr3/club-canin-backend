package org.mns.clubcaninbackend.dto;

/**
 * KPI della dashboard admin, ognuno calcolato con una query di conteggio.
 * tauxRemplissage è tra 0 e 1, la percentuale la fa il frontend.
 */
public record AdminStats(
        long adherentsActifs,
        long chiensInscrits,
        long seancesSemaine,
        double tauxRemplissage,
        long reservationsAVenir
) {
}
