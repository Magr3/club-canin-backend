package org.mns.clubcaninbackend.dto;

import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.model.ReservationStatus;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Riga della lista prenotazioni dell'admin.
 * Gli stati sono solo CONFIRMED e CANCELLED: "Terminée" lo calcola il frontend dalla data della séance.
 * Del proprietario solo id e nome, del cane nome ed età.
 */
public record AdminReservationItem(
        OwnerSummary owner,
        DogSummary dog,
        CourseSummary course,
        ReservationStatus reservationStatus
) {

    public record OwnerSummary(Integer id, String firstName, String lastName) {}

    public record DogSummary(Integer id, String name, Integer ageInMonths) {}

    public record CourseSummary(Integer id, CourseTypeSummary courseType, LocalDate date,
                                LocalTime startTime) {}

    public record CourseTypeSummary(String name) {}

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
