package org.mns.clubcaninbackend.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Dog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Integer id;

    @NotBlank
    @Size(min = 2, max = 50)
    @Column(nullable = false, length = 50)
    protected String name;

    @NotBlank
    @Size(min = 2, max = 10)
    @Column(nullable = false, length = 10)
    protected String sex;

    @NotNull
    @Past
    @Column(name = "date_of_birth", nullable = false)
    protected LocalDate dateOfBirth;

    @Size(max = 500)
    @Column(name = "medical_notes", length = 500)
    protected String medicalNotes;

    @Size(max = 255)
    @Column(length = 255)
    protected String photo;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    protected AppUser user;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "breed_id", nullable = false)
    protected Breed breed;

    @OneToMany(mappedBy = "dog")
    protected List<Reservation> reservations = new ArrayList<>();

}
