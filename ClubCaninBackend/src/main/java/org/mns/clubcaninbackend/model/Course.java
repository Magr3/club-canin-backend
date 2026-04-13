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

    public interface OnUpdate {};
    public interface OnCreate {};

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Integer id;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(nullable = false)
    protected LocalDate date;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "course_status", nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    protected CourseStatus courseStatus;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Min(value = 1, groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "max_participants", nullable = false)
    protected Integer maxParticipants;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "start_time", nullable = false)
    protected LocalTime startTime;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "end_time", nullable = false)
    protected LocalTime endTime;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @ManyToOne
    @JoinColumn(name = "coach_id", nullable = false)
    protected Coach coach;

    @NotNull(groups = {OnCreate.class})
    @ManyToOne
    @JoinColumn(name = "course_type_id", nullable = false)
    protected CourseType courseType;

    @OneToMany(mappedBy = "course")
    protected List<Reservation> reservations = new ArrayList<>();

}
