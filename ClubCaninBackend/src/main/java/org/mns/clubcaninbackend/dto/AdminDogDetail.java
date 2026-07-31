package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.mns.clubcaninbackend.model.Breed;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.model.ReservationStatus;
import org.mns.clubcaninbackend.model.Sex;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Proiezione della <b>fiche cane dell'admin</b> ({@code GET /dog/detail/{id}}, maquette
 * {@code 11b_chien_fiche_detail}). Come {@link AdminDogItem} è una superficie separata dallo scoping
 * owner di {@code GET /dog/{id}} (403 su cane altrui): l'admin le vede tutte per la <b>gestione
 * amministrativa del club</b>.
 *
 * <p><b>Punto RGPD — scelte esplicite a finalità dichiarata.</b>
 * <ul>
 *   <li><b>Informations</b> del cane ({@code name}, {@code sex}, {@code dateOfBirth},
 *       {@code ageInMonths} derivata, {@code breed.name}): identificarlo. Il campo {@code Puce}/
 *       microchip mostrato dalla maquette <b>non è modellato</b> su {@code Dog}: è omesso (non si
 *       inventa un campo dal front).</li>
 *   <li><b>Proprietario</b>: qui, a differenza del ticket 19 (coach, solo id/nome), si
 *       <b>includono</b> {@code email} e {@code phoneNumber}. La finalità è la gestione
 *       amministrativa: l'admin è il <b>guichet</b> che contatta il socio, e la maquette li mostra
 *       nella card proprietario. Scelta esplicita, non default.</li>
 *   <li><b>{@code medicalNotes}</b> incluse (suivi vétérinaire), a finalità di gestione. Può essere
 *       {@code null} (serializzato, non omesso).</li>
 *   <li><b>Historique des cours</b>: le prenotazioni del cane con la séance relativa (passate e
 *       future, <b>ogni stato</b>). Espone <b>due</b> stati distinti, non uno: il
 *       {@code courseStatus} della <b>séance</b> (OPEN/COMPLETED/CANCELLED — cosa è stato
 *       programmato) e il {@code reservationStatus} della <b>prenotazione</b> (CONFIRMED/CANCELLED —
 *       cosa ha fatto il cane). Senza il secondo, un cane che ha <b>disdetto</b> una séance
 *       regolarmente svolta sarebbe indistinguibile da uno che vi ha <b>partecipato</b> (entrambi
 *       {@code courseStatus=COMPLETED}): la fiche mostrerebbe un dato <b>falso</b>, non incompleto. Le
 *       CANCELLED <b>non</b> si filtrano: sapere che un socio ha disdetto è un dato di gestione
 *       legittimo — si <b>qualifica</b>, non si nasconde (stessa logica del ticket 22).</li>
 *   <li><b>Competenze acquisite</b> ({@code skillId, name, acquisitionDate}): reinterpretazione
 *       vincolante (ADR-0005) dei «commentaires du coach» della maquette — nel dominio il feedback
 *       del coach <b>è</b> un {@code AcquiredSkill} (competenza validata), non un commento libero
 *       (stesso principio del 21b).</li>
 * </ul>
 * Mai l'entità {@code Dog}/{@code Member} nuda: fuori dal payload restano {@code password}, il grafo
 * {@code owner.dogs}, le prenotazioni non pertinenti e ogni campo non necessario. Minimizzazione a
 * finalità dichiarata.
 */
public record AdminDogDetail(
        Integer id,
        String name,
        BreedSummary breed,
        Sex sex,
        LocalDate dateOfBirth,
        Integer ageInMonths,
        // note mediche incluse a finalità di gestione; null (serializzato) se assenti.
        String medicalNotes,
        // qui email/telefono inclusi: l'admin è il guichet che contatta il socio (a differenza del 19).
        OwnerCard owner,
        List<CourseHistoryItem> courseHistory,
        List<SkillSummary> acquiredSkills
) {

    /** Del cane basta la razza per etichetta: nome, mai id/relazioni. */
    public record BreedSummary(String name) {}

    /** Il proprietario con i recapiti: l'admin lo contatta per la gestione del club. */
    public record OwnerCard(Integer id, String firstName, String lastName,
                            String email, String phoneNumber) {}

    /**
     * Una séance nella storia del cane. Due stati distinti: {@code courseStatus} è lo stato della
     * <b>séance</b> (cosa è stato programmato), {@code reservationStatus} è lo stato della
     * <b>prenotazione</b> del cane (cosa ha fatto — CONFIRMED = partecipazione, CANCELLED = disdetta).
     * Del coach basta il nome (chi ha tenuto il corso); del tipo il nome (etichetta della séance).
     */
    public record CourseHistoryItem(Integer courseId, LocalDate date, String courseTypeName,
                                    CoachSummary coach, CourseStatus courseStatus,
                                    ReservationStatus reservationStatus) {}

    /** Del coach basta il nome per la storia: nessun recapito. */
    public record CoachSummary(String firstName, String lastName) {}

    /** Una competenza acquisita dal cane: id/nome della skill + data di validazione. */
    public record SkillSummary(Integer skillId, String name, LocalDate acquisitionDate) {}

    /**
     * Costruisce la fiche dal cane (con {@code breed}/{@code owner} già caricati), dalle sue
     * prenotazioni (con {@code course}/{@code courseType}/{@code coach} già caricati, no N+1) e dalle
     * competenze acquisite (con {@code skill} già caricata). {@code courseHistory} ordinato per
     * data/ora della séance; {@code acquiredSkills} per {@code skillId} — output stabile.
     */
    public static AdminDogDetail of(Dog dog, List<Reservation> reservations,
                                    List<AcquiredSkill> acquired) {
        Breed breed = dog.getBreed();
        Member owner = dog.getOwner();

        List<CourseHistoryItem> history = reservations.stream()
                .map(reservation -> {
                    Course course = reservation.getCourse();
                    Coach coach = course.getCoach();
                    return new CourseHistoryItem(
                            course.getId(),
                            course.getDate(),
                            course.getCourseType().getName(),
                            new CoachSummary(coach.getFirstName(), coach.getLastName()),
                            course.getCourseStatus(),
                            reservation.getReservationStatus());
                })
                .toList();

        List<SkillSummary> skills = acquired.stream()
                .map(a -> new SkillSummary(a.getSkill().getId(), a.getSkill().getName(),
                        a.getAcquisitionDate()))
                .sorted(Comparator.comparing(SkillSummary::skillId))
                .toList();

        return new AdminDogDetail(
                dog.getId(),
                dog.getName(),
                new BreedSummary(breed.getName()),
                dog.getSex(),
                dog.getDateOfBirth(),
                dog.getAgeInMonths(),
                dog.getMedicalNotes(),
                new OwnerCard(owner.getId(), owner.getFirstName(), owner.getLastName(),
                        owner.getEmail(), owner.getPhoneNumber()),
                history,
                skills
        );
    }
}
