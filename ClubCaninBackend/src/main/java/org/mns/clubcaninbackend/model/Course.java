package org.mns.clubcaninbackend.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Integer id;

    @NotNull
    @Column(nullable = false)
    protected LocalDate date;

    @NotNull
    @Column(name = "course_status", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    protected CourseStatus courseStatus;

    @NotNull
    @Min(1)
    @Column(name = "max_participants", nullable = false)
    protected Integer maxParticipants;

    @NotNull
    @Column(name = "start_time", nullable = false)
    protected LocalTime startTime;

    @NotNull
    @Column(name = "end_time", nullable = false)
    protected LocalTime endTime;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "coach_id", nullable = false)
    protected Coach coach;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "course_type_id", nullable = false)
    protected CourseType courseType;

    @OneToMany(mappedBy = "course")
    protected List<Reservation> reservations = new ArrayList<>();

}
