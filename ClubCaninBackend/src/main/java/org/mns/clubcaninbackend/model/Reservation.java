package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.mns.clubcaninbackend.view.ReservationView;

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
    @JsonView(ReservationView.class)
    private Key id;

    @ManyToOne
    @MapsId("courseId")
    @JoinColumn(name = "course_id")
    @JsonView(ReservationView.class)
    protected Course course;

    @ManyToOne
    @MapsId("dogId")
    @JoinColumn(name = "dog_id")
    @JsonView(ReservationView.class)
    protected Dog dog;

    @NotNull
    @Column(name = "reservation_status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @JsonView(ReservationView.class)
    protected ReservationStatus reservationStatus;

    @NotNull
    @PastOrPresent
    @Column(name = "made_at")
    @JsonView(ReservationView.class)
    protected LocalDateTime madeAt;

    @Size(max = 500)
    @Column(length = 500)
    @JsonView(ReservationView.Detail.class)
    protected String comment;

}
