package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.mns.clubcaninbackend.model.Skill;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Regole per accettare una prenotazione.
 * Non accede al DB e la data di oggi arriva come parametro, così si testa facilmente con JUnit.
 * Ordine dei controlli:
 * 1. il cane è del socio (403) - prima di tutto, per non dare informazioni su cani di altri
 * 2. socio ACTIVE (422)
 * 3. séance OPEN (422)
 * 4. séance non passata (422)
 * 5. età del cane giusta alla data del corso (422)
 * 6. il cane ha le competenze richieste (422)
 * 7. non già iscritto (409)
 * 8. posti disponibili (422) - per ultimo perché è l'unico controllo fatto sotto lock
 */
@Component
public class BookingPolicy {

    /**
     * @param confirmedCount prenotazioni CONFIRMED già presenti sul corso
     * @param alreadyConfirmed true se il cane è già iscritto a questo corso
     * @param dogSkillIds id delle skill acquisite dal cane
     * @param today data di riferimento (parametro per poterla fissare nei test)
     * @return vuoto se la prenotazione è accettata, altrimenti il motivo del rifiuto
     */
    public Optional<BookingRejectionReason> evaluate(Course course, Dog dog, Member requester,
                                                     long confirmedCount, boolean alreadyConfirmed,
                                                     Set<Integer> dogSkillIds, LocalDate today) {
        // 1. Il cane deve essere del socio loggato.
        if (!dog.isOwnedBy(requester)) {
            return Optional.of(BookingRejectionReason.DOG_NOT_OWNED);
        }
        // 2. Socio ACTIVE.
        if (requester.getMemberStatus() != MemberStatus.ACTIVE) {
            return Optional.of(BookingRejectionReason.MEMBER_NOT_ACTIVE);
        }
        // 3. Séance aperta.
        if (course.getCourseStatus() != CourseStatus.OPEN) {
            return Optional.of(BookingRejectionReason.COURSE_NOT_OPEN);
        }
        // 4. Séance non passata.
        if (course.getDate().isBefore(today)) {
            return Optional.of(BookingRejectionReason.COURSE_IN_PAST);
        }
        // 5. Età alla data del corso, in mesi.
        if (!isAgeEligible(dog, course)) {
            return Optional.of(BookingRejectionReason.AGE_NOT_ELIGIBLE);
        }
        // 6. Competenze richieste dal tipo di corso.
        Set<Integer> requiredSkillIds = course.getCourseType().getRequiredSkills().stream()
                .map(Skill::getId)
                .collect(Collectors.toSet());
        if (!dogSkillIds.containsAll(requiredSkillIds)) {
            return Optional.of(BookingRejectionReason.MISSING_REQUIRED_SKILLS);
        }
        // 7. Già iscritto.
        if (alreadyConfirmed) {
            return Optional.of(BookingRejectionReason.DUPLICATE);
        }
        // 8. Posti: contano solo le CONFIRMED.
        if (confirmedCount >= course.getMaxParticipants()) {
            return Optional.of(BookingRejectionReason.COURSE_FULL);
        }
        return Optional.empty();
    }

    /** Età del cane in mesi alla data del corso. ageMax null = nessun limite massimo. */
    private boolean isAgeEligible(Dog dog, Course course) {
        CourseType type = course.getCourseType();
        long ageInMonths = ChronoUnit.MONTHS.between(dog.getDateOfBirth(), course.getDate());
        boolean aboveMin = ageInMonths >= type.getAgeMin();
        boolean belowMax = type.getAgeMax() == null || ageInMonths <= type.getAgeMax();
        return aboveMin && belowMax;
    }
}
