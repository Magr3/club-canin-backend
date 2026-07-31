package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.model.ReservationStatus;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Proiezione di una prenotazione per la <b>lista prenotazioni dell'admin</b>
 * ({@code GET /reservation/list}, maquette {@code 07_reservations_liste}, ticket 35).
 *
 * <p><b>Perché una superficie nuova dove la rimozione era corretta.</b> Il vecchio
 * {@code GET /reservation/list} è stato rimosso nell'hardening 02 perché faceva {@code findAll()}
 * per <b>qualunque</b> utente autenticato e serializzava l'<b>entità {@code Reservation}</b> nuda
 * (grafo completo): due difetti — autorizzazione assente + over-exposure. Questa è la <b>stessa
 * risorsa con una superficie diversa</b>: gated {@code @IsAdmin} (solo il responsable du club, che
 * ha la finalità di gestione) e ridotta a una projection costruita apposta. La coincidenza del path
 * è voluta: «rimuovere una falla» e «servire un bisogno» non sono in contraddizione se la superficie
 * cambia.
 *
 * <p><b>Discordanza maquette↔dominio sullo stato.</b> La maquette mostra 4 stati (Confirmée / En
 * attente / Terminée / Annulée) con bottoni Valider/Refuser sulle righe «En attente». Il dominio
 * <b>non</b> li sostiene: {@code ReservationStatus} ha <b>solo</b> {@code CONFIRMED} e
 * {@code CANCELLED} ({@code POST /reservation} persiste direttamente {@code CONFIRMED} sotto
 * {@code BookingPolicy} — nessuno stato «pending», nessun workflow di validazione). La projection
 * espone quindi lo {@code reservationStatus} <b>reale</b> (a 2 valori) più {@code course.date}: la
 * label derivata «Terminée» ({@code CONFIRMED && course.date < oggi}) la calcola il <b>FE</b>, così
 * il backend resta fedele all'enum. «En attente» e i bottoni di validazione non si modellano (sarebbe
 * dominio nuovo).
 *
 * <p><b>Minimizzazione.</b> Mai l'entità {@code Reservation}/{@code Dog}/{@code Member} nuda: fuori
 * dal payload restano {@code password}, il grafo {@code owner.dogs}/{@code reservations} e ogni campo
 * non necessario alla lista. Del proprietario solo l'identità (per il link alla fiche), del cane
 * nome + età (la maquette mostra «Nala (4 m)»), della séance id + tipo + data/ora. Il campo
 * {@code comment} della prenotazione <b>non</b> è esposto: la colonna «Commentaire coach» della
 * maquette è, nel dominio, un {@code AcquiredSkill} (ADR-0005), non una nota di prenotazione — non si
 * spaccia l'una per l'altra.
 */
public record AdminReservationItem(
        OwnerSummary owner,
        DogSummary dog,
        CourseSummary course,
        ReservationStatus reservationStatus
) {

    /** Il minimo per identificare il proprietario e linkare alla sua fiche adhérent. */
    public record OwnerSummary(Integer id, String firstName, String lastName) {}

    /** Del cane: nome ed età in mesi (la maquette mostra «Nala (4 m)»). {@code ageInMonths} derivata. */
    public record DogSummary(Integer id, String name, Integer ageInMonths) {}

    /** Della séance: id, tipo (per l'etichetta), data e ora d'inizio. Nessun grafo del corso. */
    public record CourseSummary(Integer id, CourseTypeSummary courseType, LocalDate date,
                                LocalTime startTime) {}

    /** Del tipo di corso basta il nome per l'etichetta della séance. */
    public record CourseTypeSummary(String name) {}

    /**
     * Mappa la prenotazione (con {@code dog}, {@code dog.owner}, {@code course} e
     * {@code course.courseType} già caricati dalla query aggregata, no N+1) nella voce di lista.
     * {@code ageInMonths} è derivata da {@code dateOfBirth} alla lettura.
     */
    public static AdminReservationItem of(Reservation reservation) {
        Dog dog = reservation.getDog();
        Member owner = dog.getOwner();
        Course course = reservation.getCourse();
        return new AdminReservationItem(
                new OwnerSummary(owner.getId(), owner.getFirstName(), owner.getLastName()),
                new DogSummary(dog.getId(), dog.getName(), dog.getAgeInMonths()),
                new CourseSummary(
                        course.getId(),
                        new CourseTypeSummary(course.getCourseType().getName()),
                        course.getDate(),
                        course.getStartTime()),
                reservation.getReservationStatus()
        );
    }
}
