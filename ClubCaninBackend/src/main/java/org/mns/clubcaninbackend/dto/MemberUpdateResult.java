package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.MemberStatus;

/** Risposta di PUT /member/{id}: nuovo stato e quante prenotazioni sono state annullate (0 se nessuna). */
public record MemberUpdateResult(
        int id,
        MemberStatus memberStatus,
        int cancelledReservations
) {}
