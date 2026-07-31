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

    // Server-owned per ogni AppUser: la data d'iscrizione e' "adesso", mai dettata dal client -> nessuna
    // validazione OnCreate qui (esigerla rifiuterebbe con 400 il payload reale del FE, che non la manda:
    // stessa classe di 38/41). L'invariante "mai null" e' garantita in un punto solo dal @PrePersist sotto
    // (copre member/coach/user/register), non da N controller separati. Vedi 41a/41b + censimento 42.
    @Column(name = "registration_date", nullable = false)
    @JsonView(AppUserView.class)
    protected LocalDate registrationDate;

    // isAdmin e' server-owned come registrationDate: i controller lo forzano a false in create, l'update lo
    // preserva dal DB (mai letto dal body), e il default di campo qui vale false. Nessun @NotNull(OnCreate):
    // sarebbe irraggiungibile (constraint morto) e direbbe al client di mandare cio' che il server ignora.
    @Column(name = "is_admin", nullable = false)
    @JsonView(AppUserView.class)
    protected Boolean isAdmin = false;

    @OneToMany(mappedBy = "sender")
    protected List<Message> sentMessages = new ArrayList<>();

    /**
     * La data d'iscrizione e' server-owned per <b>ogni</b> {@code AppUser} : e' "adesso" al momento della
     * creazione, mai un valore del client. Garantirla in un punto solo — qui, alla persistenza — evita di
     * ripetere {@code setRegistrationDate(now())} in ogni controller di creazione ({@code POST /member},
     * {@code /coach}, {@code /user}, {@code register}) e di dimenticarlo nel prossimo (il buco del 41a su
     * {@code createCoach}/{@code createUser}). Scatta solo su {@code persist} (insert), non su {@code merge}
     * (update) : il {@code PUT} preserva la data dal DB e questo callback non la tocca. Se il chiamante l'ha
     * gia' impostata (es. {@code register}), resta la sua. Vedi 41b + censimento 42.
     */
    @PrePersist
    protected void assignRegistrationDateIfMissing() {
        if (registrationDate == null) {
            registrationDate = LocalDate.now();
        }
    }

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
