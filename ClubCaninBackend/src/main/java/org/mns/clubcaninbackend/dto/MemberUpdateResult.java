package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.MemberStatus;

/**
 * Esito di un {@code PUT /member/{id}} (admin): lo stato risultante del membre e quante prenotazioni
 * la cascata di sospensione ha annullato in <b>questa</b> chiamata. {@code cancelledReservations} e 0
 * quando la cascata non scatta (aggiornamento anagrafico ACTIVE&rarr;ACTIVE, re-PUT su gia sospeso,
 * riattivazione &rarr;ACTIVE): cosi l'admin vede sempre quanti posti ha liberato.
 *
 * <p>Proiezione data-minimized: espone solo {@code id, memberStatus, cancelledReservations}, mai il
 * grafo {@code Member} (email, password, prenotazioni).
 */
public record MemberUpdateResult(
        int id,
        MemberStatus memberStatus,
        int cancelledReservations
) {}
