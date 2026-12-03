package org.mns.clubcaninbackend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Body di POST /reservation: solo séance e cane. Il proprietario viene dal JWT. */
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
