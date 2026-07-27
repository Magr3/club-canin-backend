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

    public interface OnCreate {}
    public interface OnUpdate {}

    @Getter
    @Setter
    @Embeddable
    @AllArgsConstructor
    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        @Column(name = "course_id")
        @JsonView(ReservationView.class)
        Integer courseId;
        @Column(name = "dog_id")
        @JsonView(ReservationView.class)
        Integer dogId;
    }

    @EmbeddedId
    @JsonView(ReservationView.class)
    private Key id;

    @NotNull(groups = OnCreate.class)
    @ManyToOne
    @MapsId("courseId")
    @JoinColumn(name = "course_id", foreignKey = @ForeignKey(name = "fk_reservation_course"))
    @JsonView(ReservationView.class)
    protected Course course;

    @NotNull(groups = OnCreate.class)
    @ManyToOne
    @MapsId("dogId")
    @JoinColumn(name = "dog_id", foreignKey = @ForeignKey(name = "fk_reservation_dog"))
    @JsonView(ReservationView.class)
    protected Dog dog;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "reservation_status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @JsonView(ReservationView.class)
    protected ReservationStatus reservationStatus;

    @NotNull(groups = OnCreate.class)
    @PastOrPresent(groups = OnCreate.class)
    @Column(name = "made_at")
    @JsonView(ReservationView.class)
    protected LocalDateTime madeAt;

    @Size(max = 500, groups = {OnCreate.class, OnUpdate.class})
    @Column(length = 500)
    @JsonView(ReservationView.Detail.class)
    protected String comment;

    /**
     * Annulla la prenotazione: transizione a {@link ReservationStatus#CANCELLED} (verbo di
     * dominio, non una DELETE fisica — la riga sopravvive come traccia del fatto). Idempotente:
     * annullare una prenotazione gia CANCELLED e un no-op. Libera un posto, perche i posti
     * occupati contano solo le CONFIRMED.
     */
    public void cancel() {
        this.reservationStatus = ReservationStatus.CANCELLED;
    }

}
