package org.mns.clubcaninbackend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Corpo di {@code POST /reservation}: solo seance + cane (per id). Il proprietario NON e nel
 * body — arriva dal JWT (anti-IDOR). Forma: {@code { "course": { "id": 1 }, "dog": { "id": 7 } }}.
 */
public record BookingRequest(
        @NotNull @Valid IdRef course,
        @NotNull @Valid IdRef dog
) {
    public record IdRef(@NotNull Integer id) {}

    public Integer courseId() {
        return course.id();
    }

    public Integer dogId() {
        return dog.id();
    }
}
