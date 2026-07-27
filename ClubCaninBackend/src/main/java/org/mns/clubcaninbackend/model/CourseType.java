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
import org.mns.clubcaninbackend.view.CourseTypeView;
import org.mns.clubcaninbackend.view.CourseView;
import org.mns.clubcaninbackend.view.ReservationView;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class CourseType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonView({CourseTypeView.class, CourseView.class, ReservationView.class})
    protected Integer id;

    @NotBlank
    @JsonView({CourseTypeView.class, CourseView.class, ReservationView.class})
    @Size(min = 2, max = 100)
    @Column(nullable = false, length = 100)
    protected String name;

    @NotBlank
    @Size(max = 500)
    @Column(nullable = false, length = 500)
    @JsonView({CourseTypeView.class, CourseView.class, ReservationView.class})
    protected String description;

    @NotNull
    @Min(0)
    @Column(name = "age_min", nullable = false)
    @JsonView(CourseTypeView.class)
    protected Integer ageMin;

    // Nullable: `null` significa «nessun limite superiore» (band aperto, es. Adulte 24+).
    // Vedi ticket 04-seed: il 05a tratta ageMax == null come «idoneo a qualsiasi età >= ageMin».
    @Min(0)
    @Column(name = "age_max")
    @JsonView(CourseTypeView.class)
    protected Integer ageMax;

    @Size(max = 255)
    @Column(length = 255)
    @JsonView({CourseTypeView.class, CourseView.class, ReservationView.class})
    protected String image;

    @ManyToMany
    @JoinTable(
            name="course_type_skill",
            joinColumns = @JoinColumn(name = "course_type_id"),
            inverseJoinColumns = @JoinColumn(name = "skill_id"),
            foreignKey = @ForeignKey(name = "fk_cts_course_type"),
            inverseForeignKey = @ForeignKey(name = "fk_cts_skill")
    )

    @JsonView(CourseTypeView.Detail.class)
    protected Set<Skill> requiredSkills = new HashSet<>();
}
