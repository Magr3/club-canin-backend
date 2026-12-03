package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.CourseStatus;

/** Risposta di PUT /course/{id}: nuovo stato e quante prenotazioni sono state annullate (0 se nessuna). */
public record CourseUpdateResult(
        int id,
        CourseStatus courseStatus,
        int cancelledReservations
) {}
