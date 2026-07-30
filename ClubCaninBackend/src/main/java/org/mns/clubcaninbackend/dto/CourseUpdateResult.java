package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.CourseStatus;

/**
 * Esito di un {@code PUT /course/{id}} (admin): lo stato risultante della seance e quante
 * prenotazioni la cascata di annullamento ha portato da {@code CONFIRMED} a {@code CANCELLED} in
 * <b>questa</b> chiamata. {@code cancelledReservations} e 0 quando la cascata non scatta (update
 * anagrafico/riprogrammazione, re-PUT su una seance gia {@code CANCELLED}): cosi l'admin vede sempre
 * quanti soci ha colpito l'annullamento.
 *
 * <p>Duale, lato seance, del {@link MemberUpdateResult} (cascata di sospensione lato membre).
 * Proiezione data-minimized: espone solo {@code id, courseStatus, cancelledReservations}, mai il
 * grafo {@code Course} (coach, prenotazioni, tipo).
 */
public record CourseUpdateResult(
        int id,
        CourseStatus courseStatus,
        int cancelledReservations
) {}
