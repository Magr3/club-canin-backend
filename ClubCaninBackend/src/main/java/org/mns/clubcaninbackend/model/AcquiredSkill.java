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

    // Su create il coach validatore e l'attore messo dal server, non un campo del body: per un coach
    // chiamante e se stesso (dal JWT, mai dal body — anti-falsificazione del validatore), per un admin
    // e il coach designato nel corpo. La regola vive nel AcquiredSkillService; niente @NotNull(OnCreate)
    // qui (stesso principio dell'owner del cane e del sender dei messaggi). La non-nullita resta
    // garantita dal vincolo DB (nullable = false). Su update (@IsAdmin) il coach resta obbligatorio.
    @NotNull(groups = {OnUpdate.class})
    @ManyToOne
    @JoinColumn(name = "coach_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_acquired_skill_coach"))
    @JsonView(AcquiredSkillView.class)
    protected Coach coach;

    // Su create la data d'acquisizione segue la STESSA regola del coach qui sopra, perche' e' lo stesso
    // tipo di dato: non un'informazione che il client sceglie, ma la traccia di QUANDO l'attore ha agito.
    // Per un coach chiamante e' l'istante della validazione, imposto dal server (LocalDate.now()) e mai
    // letto dal body; per un admin — che registra a posteriori la validazione altrui — resta il campo del
    // corpo, obbligatorio e non nel futuro. Entrambe le regole vivono nell'AcquiredSkillService, quindi
    // niente @NotNull/@PastOrPresent(OnCreate) qui: una bean-validation sul campo non sa distinguere i due
    // chiamanti e rifiutava con 400 ogni validazione fatta da una seance futura (il FE inviava la data
    // della seance). La non-nullita' resta garantita dal vincolo DB (nullable = false).
    // Su update (@IsAdmin) il campo e' comunque riscritto dal record esistente nel controller.
    @Column(name = "acquisition_date", nullable = false)
    @JsonView(AcquiredSkillView.class)
    protected LocalDate acquisitionDate;
}
