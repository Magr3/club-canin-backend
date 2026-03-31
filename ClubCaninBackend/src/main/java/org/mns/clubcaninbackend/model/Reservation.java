package org.mns.clubcaninbackend.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Reservation {

    @Getter
    @Setter
    @Embeddable
    @AllArgsConstructor
    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        @Column(name = "course_id")
        Integer courseId;
        @Column(name = "dog_id")
        Integer dogId;
    }

    @EmbeddedId
    private Key id;

    @ManyToOne
    @MapsId("courseId")
    @JoinColumn(name = "course_id")
    protected Course course;

    @ManyToOne
    @MapsId("dogId")
    @JoinColumn(name = "dog_id")
    protected Dog dog;

    @NotNull
    @Column(name = "reservation_status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    protected ReservationStatus reservationStatus;

    @NotNull
    @PastOrPresent
    @Column(name = "made_at")
    protected LocalDateTime madeAt;

    @Size(max = 500)
    @Column(length = 500)
    protected String comment;

}
