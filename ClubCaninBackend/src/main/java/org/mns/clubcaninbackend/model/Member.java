package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mns.clubcaninbackend.view.AppUserView;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Member extends AppUser {

    // Solo OnUpdate: il PUT esige lo stato (il metier legge la transizione voluta). In creazione NO — e'
    // server-owned, forzato ad ACTIVE dal controller (come isAdmin): esigerlo dal client sul gruppo OnCreate
    // rifiuterebbe con 400 il body che il FE invia davvero (senza stato). Vedi 41/41a.
    @NotNull(groups = {OnUpdate.class})
    @Column(name = "member_status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @JsonView(AppUserView.class)
    protected MemberStatus memberStatus;

    // Solo un Member (proprietario) possiede cani: la collezione vive qui, non su AppUser.
    @OneToMany(mappedBy = "owner")
    @JsonView(AppUserView.Detail.class)
    protected List<Dog> dogs = new ArrayList<>();

    /** Un membre BANNED est interdit d'authentification (cf. AppUserDetails.isEnabled). */
    @Override
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isBanned() {
        return memberStatus == MemberStatus.BANNED;
    }

    /** Seul un membre ACTIVE peut ecrire : un suspendu (ou banni) ne passe pas le gate @IsActiveMember. */
    @Override
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isActiveMember() {
        return memberStatus == MemberStatus.ACTIVE;
    }

    /** Pour un membre, ecrire son profil = etre actif : un suspendu ne le modifie pas (ticket 12). */
    @Override
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isProfileWritable() {
        return isActiveMember();
    }

}
