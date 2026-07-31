package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mns.clubcaninbackend.view.CourseView;
import org.mns.clubcaninbackend.view.ReservationView;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Course {

    public interface OnUpdate {};
    public interface OnCreate {};

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonView({CourseView.class, ReservationView.class})
    protected Integer id;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(nullable = false)
    @JsonView({CourseView.class, ReservationView.class})
    protected LocalDate date;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "course_status", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    @JsonView(CourseView.class)
    protected CourseStatus courseStatus;

    // Non modificabile dall'admin (D7: minimo dichiarato ma mai applicato da BookingPolicy; il form non
    // raccoglie il campo): come courseType è preservato dal record sull'update e defaultato sulla creazione se
    // assente. Non richiesto nel body — chiederlo @NotNull rifiuterebbe (400) i PUT/POST del FE che non lo mandano.
    @Min(value = 1, groups = {OnCreate.class})
    @Column(name = "min_participants", nullable = false)
    @JsonView(CourseView.class)
    protected Integer minParticipants;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Min(value = 1, groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "max_participants", nullable = false)
    @JsonView(CourseView.class)
    protected Integer maxParticipants;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "start_time", nullable = false)
    @JsonView({CourseView.class, ReservationView.class})
    protected LocalTime startTime;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "end_time", nullable = false)
    @JsonView({CourseView.class, ReservationView.class})
    protected LocalTime endTime;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @ManyToOne
    @JoinColumn(name = "coach_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_course_coach"))
    @JsonView({CourseView.class, ReservationView.Detail.class})
    protected Coach coach;

    // Immutabile dopo la creazione: non validato in OnUpdate e sovrascritto nel controller
    @NotNull(groups = {OnCreate.class})
    @ManyToOne
    @JoinColumn(name = "course_type_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_course_course_type"))
    @JsonView({CourseView.class, ReservationView.class})
    protected CourseType courseType;

    @OneToMany(mappedBy = "course")
    @JsonView(CourseView.Detail.class)
    protected List<Reservation> reservations = new ArrayList<>();

}
