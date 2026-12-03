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
 * Scheda di un cane per l'admin.
 * Qui ci sono anche email e telefono del proprietario e le note mediche: servono all'admin per gestire il club.
 * Lo storico ha due stati diversi: quello della séance e quello della prenotazione.
 * Senza il secondo non si distingue un cane che ha partecipato da uno che ha annullato.
 */
public record AdminDogDetail(
        Integer id,
        String name,
        BreedSummary breed,
        Sex sex,
        LocalDate dateOfBirth,
        Integer ageInMonths,
        String medicalNotes,
        OwnerCard owner,
        List<CourseHistoryItem> courseHistory,
        List<SkillSummary> acquiredSkills
) {

    public record BreedSummary(String name) {}

    public record OwnerCard(Integer id, String firstName, String lastName,
                            String email, String phoneNumber) {}

    /** Una séance nello storico. courseStatus = stato della séance, reservationStatus = cosa ha fatto il cane. */
    public record CourseHistoryItem(Integer courseId, LocalDate date, String courseTypeName,
                                    CoachSummary coach, CourseStatus courseStatus,
                                    ReservationStatus reservationStatus) {}

    public record CoachSummary(String firstName, String lastName) {}

    public record SkillSummary(Integer skillId, String name, LocalDate acquisitionDate) {}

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
