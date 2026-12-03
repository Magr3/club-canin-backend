package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mns.clubcaninbackend.view.AppUserView;
import org.mns.clubcaninbackend.view.CourseView;
import org.mns.clubcaninbackend.view.DogView;
import org.mns.clubcaninbackend.view.MessageView;
import org.mns.clubcaninbackend.view.ReservationView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Inheritance (strategy = InheritanceType.JOINED)
public class AppUser {

    public interface OnUpdate {};
    public interface OnCreate {};

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonView({AppUserView.class, DogView.class, CourseView.class, ReservationView.class, MessageView.class})
    protected Integer id;

    @NotBlank(groups = {OnCreate.class, OnUpdate.class})
    @Size(min = 2, max = 50, groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "first_name", nullable = false, length = 50)
    @JsonView({AppUserView.class, DogView.class, CourseView.class, ReservationView.class, MessageView.class})
    protected String firstName;

    @NotBlank(groups = {OnCreate.class, OnUpdate.class})
    @Size(min = 2, max = 50, groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "last_name", nullable = false, length = 50)
    @JsonView({AppUserView.class, DogView.class, CourseView.class, ReservationView.class, MessageView.class})
    protected String lastName;

    @NotBlank(groups = {OnCreate.class})
    @Email(groups = {OnCreate.class})
    @Size(max = 255, groups = {OnCreate.class})
    @Column(nullable = false, unique = true, length = 255)
    @JsonView(AppUserView.class)
    protected String email;

    @Size(max = 20, groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "phone_number", length = 20)
    @JsonView(AppUserView.class)
    protected String phoneNumber;

    @NotBlank(groups = {OnCreate.class})
    @Size(min = 8, groups = {OnCreate.class})
    @Column(nullable = false, length = 255)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    protected String password;

    @Size(max = 100, groups = {OnCreate.class, OnUpdate.class})
    @Column(length = 100)
    @JsonView(AppUserView.class)
    protected String photo;

    // Data di iscrizione messa dal server nel @PrePersist qui sotto, il client non la manda.
    @Column(name = "registration_date", nullable = false)
    @JsonView(AppUserView.class)
    protected LocalDate registrationDate;

    // isAdmin lo decide il server (false in creazione, invariato in update), non arriva dal body.
    @Column(name = "is_admin", nullable = false)
    @JsonView(AppUserView.class)
    protected Boolean isAdmin = false;

    @OneToMany(mappedBy = "sender")
    protected List<Message> sentMessages = new ArrayList<>();

    /**
     * Imposta la data di iscrizione al momento dell'insert, così non devo ricordarmelo in ogni controller.
     * Non scatta in update, e se la data è già impostata la lascia.
     */
    @PrePersist
    protected void assignRegistrationDateIfMissing() {
        if (registrationDate == null) {
            registrationDate = LocalDate.now();
        }
    }

    /**
     * Un account bannato non può più autenticarsi (vedi AppUserDetails.isEnabled).
     * False di default, solo Member lo ridefinisce. @JsonIgnore per non esporre "banned" nel JSON.
     */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isBanned() {
        return false;
    }

    /**
     * Un socio attivo può scrivere (prenotare, gestire i cani, ecc.), uno sospeso può solo leggere e scrivere all'admin.
     * False di default, true solo per un Member ACTIVE. Usato da @IsActiveMember.
     */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isActiveMember() {
        return false;
    }

    /**
     * Può modificare il proprio profilo? True di default (coach e admin non vengono sospesi), Member lo ridefinisce.
     * Non uso isActiveMember perché per un coach è sempre false e prenderebbe 403. Usato da @CanWriteOwnProfile.
     */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isProfileWritable() {
        return true;
    }

}
