package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mns.clubcaninbackend.view.AppUserView;

@Getter
@Setter
@NoArgsConstructor
@Entity
public class Coach extends AppUser {

    /**
     * Un nuovo coach è sempre ACTIVE (lo forza il controller); il passaggio a INACTIVE è in CoachLifecycleService.
     * Il default ACTIVE fa sì che un PUT senza stato al massimo riattivi il coach: per disattivarlo bisogna scriverlo.
     * Un coach INACTIVE non è bannato: può ancora fare login.
     */
    @NotNull(groups = {OnUpdate.class})
    @Column(name = "status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @JsonView(AppUserView.class)
    protected CoachStatus status = CoachStatus.ACTIVE;

}
