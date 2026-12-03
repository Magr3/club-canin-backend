package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mns.clubcaninbackend.view.AppUserView;
import org.mns.clubcaninbackend.view.DogView;
import org.mns.clubcaninbackend.view.ReservationView;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Dog {

    public interface OnUpdate {};
    public interface OnCreate {};

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonView({DogView.class, AppUserView.Detail.class, ReservationView.class})
    protected Integer id;

    @NotBlank(groups = {OnCreate.class, OnUpdate.class})
    @Size(min = 2, max = 50, groups = {OnCreate.class, OnUpdate.class})
    @Column(nullable = false, length = 50)
    @JsonView({DogView.class, AppUserView.Detail.class, ReservationView.class})
    protected String name;

    @NotNull(groups = {OnCreate.class})
    @Column(nullable = false, length = 10)
    @Enumerated(EnumType.STRING)
    @JsonView( {DogView.class, AppUserView.Detail.class})
    protected Sex sex;

    @NotNull(groups = {OnCreate.class})
    @Past(groups = {OnCreate.class})
    @Column(name = "date_of_birth", nullable = false)
    @JsonView( {DogView.class, AppUserView.Detail.class})
    protected LocalDate dateOfBirth;

    @Size(max = 500, groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "medical_notes", length = 500)
    @JsonView(DogView.Detail.class)
    protected String medicalNotes;

    @Size(max = 255, groups = {OnCreate.class, OnUpdate.class})
    @Column(length = 255)
    @JsonView({DogView.class, AppUserView.Detail.class})
    protected String photo;

    // Il proprietario è un Member. Lo imposta il server dal JWT, quindi niente @NotNull; la colonna è NOT NULL.
    @ManyToOne
    @JoinColumn(name = "owner_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_dog_owner"))
    @JsonView(DogView.class)
    protected Member owner;

    @NotNull(groups = {OnCreate.class})
    @ManyToOne
    @JoinColumn(name = "breed_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_dog_breed"))
    @JsonView( {DogView.class, AppUserView.Detail.class})
    protected Breed breed;

    @OneToMany(mappedBy = "dog")
    @JsonView(DogView.Detail.class)
    protected List<Reservation> reservations = new ArrayList<>();

    /** Età in mesi calcolata da dateOfBirth, non salvata nel DB così è sempre giusta. */
    @Transient
    @JsonView({DogView.class, AppUserView.Detail.class})
    public Integer getAgeInMonths() {
        if (dateOfBirth == null) {
            return null;
        }
        return (int) ChronoUnit.MONTHS.between(dateOfBirth, LocalDate.now());
    }

    /** Controllo di proprietà (anti-IDOR). */
    public boolean isOwnedBy(Member member) {
        return owner != null && member != null
                && owner.getId() != null && owner.getId().equals(member.getId());
    }

}
