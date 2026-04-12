package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mns.clubcaninbackend.view.BreedView;
import org.mns.clubcaninbackend.view.DogView;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Breed {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonView({BreedView.class, DogView.class})
    protected Integer id;

    @NotBlank
    @Size(min = 2, max = 50)
    @Column(nullable = false, length = 50)
    @JsonView({BreedView.class, DogView.class})
    protected String name;
}
