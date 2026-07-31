package org.mns.clubcaninbackend.model;


import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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

    // Server-owned: la data d'iscrizione e' forzata a "adesso" dai controller di creazione (register e
    // POST /member), non fornita dal client -> nessuna validazione OnCreate qui (esigerla rifiuterebbe con
    // 400 il payload reale del FE, che non la manda: stessa classe di 38/41). Vedi 41a.
    @Column(name = "registration_date", nullable = false)
    @JsonView(AppUserView.class)
    protected LocalDate registrationDate;

    @NotNull(groups = {OnCreate.class})
    @Column(name = "is_admin", nullable = false)
    @JsonView(AppUserView.class)
    protected Boolean isAdmin = false;

    @OneToMany(mappedBy = "sender")
    protected List<Message> sentMessages = new ArrayList<>();

    /**
     * Un compte banni ne peut plus s'authentifier (cf. {@code AppUserDetails.isEnabled}).
     * Faux par defaut sur la base : seul un sous-type qui connait un statut de bannissement (Member)
     * peut le rendre vrai. La regle de domaine vit ici, pas dans l'infrastructure de securite.
     * {@code @JsonIgnore} : sans, Jackson exposerait ce getter booleen comme propriete "banned".
     */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isBanned() {
        return false;
    }

    /**
     * Un membre actif peut ecrire (reserver, gerer ses chiens, modifier son profil, annuler) ;
     * un suspendu ne peut que lire et ecrire a l'administration. Faux par defaut sur la base :
     * seul un Member au statut ACTIVE le rend vrai (cf. {@code Member.isActiveMember}). Support de
     * {@code @IsActiveMember} : la regle de domaine vit ici, pas dans l'infrastructure de securite.
     * {@code @JsonIgnore} : sans, Jackson exposerait ce getter booleen comme propriete "activeMember".
     */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isActiveMember() {
        return false;
    }

    /**
     * Peut-il ecrire son <b>propre</b> profil ? Vrai par defaut : un coach ou un admin ecrit toujours
     * son profil (il n'a pas de statut de suspension). Seul un Member le restreint a son statut ACTIVE
     * (cf. {@code Member.isProfileWritable}), pour que la suspension du ticket 12 gele aussi le profil.
     * Support de {@code @CanWriteOwnProfile}. Distinct de {@code isActiveMember} : ce gate-la vaut pour
     * tout {@code AppUser}, alors qu'un coach a {@code isActiveMember == false} par construction et
     * serait a tort refuse (403) sur son propre profil. La regle vit sur l'entite, pas dans la securite.
     * {@code @JsonIgnore} : sans, Jackson exposerait ce getter booleen comme propriete "profileWritable".
     */
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isProfileWritable() {
        return true;
    }

}
