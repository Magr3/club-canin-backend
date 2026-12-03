package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.mns.clubcaninbackend.view.AcquiredSkillView;

import java.io.Serializable;
import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class AcquiredSkill {

    public interface OnCreate {}
    public interface OnUpdate {}

    @Embeddable
    @AllArgsConstructor
    @NoArgsConstructor
    @EqualsAndHashCode
    public static class Key implements Serializable {
        @Column(name = "dog_id")
        Integer dogId;
        @Column(name = "skill_id")
        Integer skillId;
    }

    @EmbeddedId
    @JsonView(AcquiredSkillView.class)
    private Key id;

    @NotNull(groups = OnCreate.class)
    @ManyToOne
    @MapsId("dogId")
    @JoinColumn(name = "dog_id", foreignKey = @ForeignKey(name = "fk_acquired_skill_dog"))
    @JsonView(AcquiredSkillView.class)
    protected Dog dog;

    @NotNull(groups = OnCreate.class)
    @ManyToOne
    @MapsId("skillId")
    @JoinColumn(name = "skill_id", foreignKey = @ForeignKey(name = "fk_acquired_skill_skill"))
    @JsonView(AcquiredSkillView.class)
    protected Skill skill;

    // Il coach che valida lo decide il server (vedi AcquiredSkillService), quindi niente @NotNull in creazione.
    // La colonna resta NOT NULL nel DB.
    @NotNull(groups = {OnUpdate.class})
    @ManyToOne
    @JoinColumn(name = "coach_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_acquired_skill_coach"))
    @JsonView(AcquiredSkillView.class)
    protected Coach coach;

    // Anche la data la decide il service: per un coach è oggi, per un admin arriva dal body (non nel futuro).
    // Un @PastOrPresent qui non distingue i due casi e rifiutava le validazioni fatte da una séance futura.
    @Column(name = "acquisition_date", nullable = false)
    @JsonView(AcquiredSkillView.class)
    protected LocalDate acquisitionDate;
}
