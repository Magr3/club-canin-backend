package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.Breed;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Sex;

/**
 * Proiezione di un cane per la <b>lista cani dell'admin</b> ({@code GET /dog/list}, maquette
 * {@code 11_chiens_liste}). Superficie <b>separata</b> dallo scoping owner di {@code GET /dog}
 * (owner dal JWT, 403 su cane altrui): l'admin non è un {@code Member}, non possiede cani, e deve
 * poterli leggere tutti per la <b>gestione amministrativa del club</b> (stessa finalità dichiarata
 * del ticket 19 per il coach).
 *
 * <p><b>Punto RGPD — scelta a finalità dichiarata, non residuo di serializzazione.</b> Questa vista
 * espone a chi <b>non è il proprietario</b> dati del cane (nome/razza/sesso/età, {@code medicalNotes})
 * e l'<b>identità</b> del proprietario. La finalità è la gestione amministrativa; per la lista basta
 * <b>identificare</b> il proprietario e linkare alla sua fiche, quindi solo {@code id/firstName/
 * lastName}, <b>nessun recapito</b> (email/telefono restano alla fiche {@link AdminDogDetail}, dove
 * l'admin è il guichet che contatta il socio). La <b>categoria</b> (Chiot/Junior/Adulte) la deriva il
 * FE dalla soglia su {@code ageInMonths}: non è un campo entità. Mai l'entità {@code Dog} nuda: fuori
 * dal payload restano {@code password}, il grafo {@code owner.dogs}/{@code reservations} e ogni campo
 * non necessario. Minimizzazione a finalità dichiarata.
 */
public record AdminDogItem(
        Integer id,
        String name,
        BreedSummary breed,
        Sex sex,
        Integer ageInMonths,
        // note mediche incluse a finalità di gestione amministrativa; null (serializzato) se assenti.
        String medicalNotes,
        // solo l'identità del proprietario per il link alla fiche; nessun recapito in lista.
        OwnerSummary owner
) {

    /** Del cane basta la razza per etichetta: nome, mai id/relazioni. */
    public record BreedSummary(String name) {}

    /** Il minimo per identificare il proprietario e linkare alla sua fiche adhérent. */
    public record OwnerSummary(Integer id, String firstName, String lastName) {}

    /**
     * Mappa il cane (con {@code breed} e {@code owner} già caricati dalla query aggregata, no N+1)
     * nella voce di lista. {@code ageInMonths} è derivata da {@code dateOfBirth} alla lettura.
     */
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
