package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mns.clubcaninbackend.view.CourseTypeView;
import org.mns.clubcaninbackend.view.SkillView;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Skill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonView({SkillView.class, CourseTypeView.Detail.class})
    protected Integer id;

    @NotBlank
    @Size(min = 2, max = 50)
    @Column(nullable = false, unique = true, length = 50)
    @JsonView({SkillView.class, CourseTypeView.Detail.class})
    protected String name;

    @ManyToMany
    @JoinTable(
            name="course_type_skill",
            joinColumns = @JoinColumn(name = "skill_id"),
            inverseJoinColumns = @JoinColumn(name = "course_type_id")
    )
    @JsonView({CourseTypeView.Detail.class})
    protected Set<CourseType> coursesType = new HashSet<>();
}
