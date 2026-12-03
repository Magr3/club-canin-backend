package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Sex;

import java.util.Comparator;
import java.util.List;

/**
 * Un partecipante nella scheda séance del coach.
 * Le note mediche ci sono di proposito: il coach deve conoscerle per la sicurezza durante la séance.
 * Del proprietario solo id e nome (per scrivergli), niente email o telefono.
 */
public record ParticipantView(
        Integer dogId,
        String name,
        Sex sex,
        Integer ageInMonths,
        BreedSummary breed,
        String medicalNotes,
        OwnerSummary owner,
        List<SkillSummary> acquiredSkills
) {

    public record BreedSummary(String name) {}

    public record OwnerSummary(Integer id, String firstName, String lastName) {}

    public record SkillSummary(Integer skillId, String name) {}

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
