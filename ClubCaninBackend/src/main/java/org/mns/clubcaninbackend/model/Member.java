package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mns.clubcaninbackend.view.AppUserView;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Member extends AppUser {

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "member_status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @JsonView(AppUserView.class)
    protected MemberStatus memberStatus;

}
