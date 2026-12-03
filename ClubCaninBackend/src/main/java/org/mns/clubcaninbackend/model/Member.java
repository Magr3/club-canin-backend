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

    // Obbligatorio solo in update: in creazione il controller lo mette ad ACTIVE.
    @NotNull(groups = {OnUpdate.class})
    @Column(name = "member_status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @JsonView(AppUserView.class)
    protected MemberStatus memberStatus;

    @OneToMany(mappedBy = "owner")
    @JsonView(AppUserView.Detail.class)
    protected List<Dog> dogs = new ArrayList<>();

    /** Un socio BANNED non può fare login. */
    @Override
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isBanned() {
        return memberStatus == MemberStatus.BANNED;
    }

    /** Solo un socio ACTIVE può scrivere. */
    @Override
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isActiveMember() {
        return memberStatus == MemberStatus.ACTIVE;
    }

    /** Un socio sospeso non può modificare il profilo. */
    @Override
    @com.fasterxml.jackson.annotation.JsonIgnore
    public boolean isProfileWritable() {
        return isActiveMember();
    }

}
