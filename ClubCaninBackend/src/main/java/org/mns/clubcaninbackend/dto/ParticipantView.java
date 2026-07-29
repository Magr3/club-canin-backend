package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Sex;

import java.util.Comparator;
import java.util.List;

/**
 * Proiezione di un <b>partecipante</b> alla scheda séance del coach ({@code GET
 * /course/{id}/participants}, caso d'uso C3/C4). È il punto RGPD più pesante del progetto: il coach
 * vede dati personali di <b>terzi</b> (cane + proprietario). Il payload è una <b>scelta esplicita a
 * finalità dichiarata</b> — sicurezza pedagogica in sessione — non un residuo di serializzazione:
 * <ul>
 *   <li><b>cane</b> ({@code name}, {@code sex}, {@code ageInMonths} derivata, {@code breed.name}):
 *       identificarlo e adattare l'esercizio;</li>
 *   <li><b>{@code medicalNotes}</b> incluse <i>di proposito</i>, a finalità di sicurezza in sessione
 *       (il box rosso {@code pc-medical} della maquette): il coach deve conoscerle per condurre
 *       l'esercizio senza rischi. Può essere {@code null};</li>
 *   <li><b>proprietario</b>: solo {@code id/firstName/lastName}, il <b>minimo</b> per identificarlo
 *       e avviare una conversazione (la messaggeria coach↔allievo esiste già, C6). <b>Nessun</b>
 *       recapito — email/telefono/foto: la messaggeria è il canale, non i recapiti;</li>
 *   <li><b>competenze già acquisite</b> ({@code skillId, name}): contesto pedagogico e base per la
 *       validazione (ticket 20) — cosa è già validato vs cosa resta.</li>
 * </ul>
 * Mai l'entità {@code Dog}/{@code Member} nuda: fuori dal payload restano prenotazioni altrui,
 * recapiti del proprietario e ogni campo non necessario alla conduzione della séance.
 */
public record ParticipantView(
        Integer dogId,
        String name,
        Sex sex,
        Integer ageInMonths,
        BreedSummary breed,
        // exposé à dessein : finalité de sécurité en séance (box pc-medical de la maquette).
        String medicalNotes,
        // minimum nécessaire à la messagerie (id + nom) ; aucun contact direct (email/téléphone).
        OwnerSummary owner,
        List<SkillSummary> acquiredSkills
) {

    /** Del cane basta la razza per etichetta: nome, mai id/relazioni. */
    public record BreedSummary(String name) {}

    /** Il minimo per identificare il proprietario e aprire la messaggeria: nessun recapito. */
    public record OwnerSummary(Integer id, String firstName, String lastName) {}

    /** Una competenza già acquisita dal cane: id per la validazione, nome per l'etichetta. */
    public record SkillSummary(Integer skillId, String name) {}

    /**
     * Costruisce la vista di un partecipante dal suo cane e dalle competenze già acquisite (già
     * filtrate su quel cane dalla query aggregata, no N+1). {@code acquiredSkills} ordinate per
     * {@code skillId} per un output stabile.
     */
    public static ParticipantView of(Dog dog, List<AcquiredSkill> acquired) {
        var owner = dog.getOwner();
        var breed = dog.getBreed();
        List<SkillSummary> skills = acquired.stream()
                .map(a -> new SkillSummary(a.getSkill().getId(), a.getSkill().getName()))
                .sorted(Comparator.comparing(SkillSummary::skillId))
                .toList();
        return new ParticipantView(
                dog.getId(),
                dog.getName(),
                dog.getSex(),
                dog.getAgeInMonths(),
                new BreedSummary(breed.getName()),
                dog.getMedicalNotes(),
                new OwnerSummary(owner.getId(), owner.getFirstName(), owner.getLastName()),
                skills
        );
    }
}
