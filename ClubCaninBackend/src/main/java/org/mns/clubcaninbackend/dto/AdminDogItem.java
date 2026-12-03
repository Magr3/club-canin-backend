package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.Breed;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Sex;

/**
 * Riga della lista cani dell'admin.
 * Del proprietario solo id e nome (per il link alla sua scheda): i contatti sono solo nel dettaglio.
 */
public record AdminDogItem(
        Integer id,
        String name,
        BreedSummary breed,
        Sex sex,
        Integer ageInMonths,
        String medicalNotes,
        OwnerSummary owner
) {

    public record BreedSummary(String name) {}

    public record OwnerSummary(Integer id, String firstName, String lastName) {}

    public static AdminDogItem of(Dog dog) {
        Breed breed = dog.getBreed();
        Member owner = dog.getOwner();
        return new AdminDogItem(
                dog.getId(),
                dog.getName(),
                new BreedSummary(breed.getName()),
                dog.getSex(),
                dog.getAgeInMonths(),
                dog.getMedicalNotes(),
                new OwnerSummary(owner.getId(), owner.getFirstName(), owner.getLastName())
        );
    }
}
