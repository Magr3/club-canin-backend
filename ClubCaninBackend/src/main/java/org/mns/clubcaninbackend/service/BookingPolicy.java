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
 * Componente metier centrale del dossier: la <b>regola di accettazione</b> della prenotazione
 * (CONTEXT.md). Funzione <b>pura</b> — nessun accesso a DB, tempo iniettato come parametro —
 * quindi e il seam di unit test principale: dati cane/eta, fascia del CourseType, stato del
 * socio, posti e competenze, decide accetta oppure il motivo di rifiuto.
 *
 * <p><b>Ordine di valutazione (deterministico e documentato):</b>
 * <ol>
 *   <li>proprieta del cane (403, anti-IDOR) — autorizzazione prima di tutto, non si rivela
 *       lo stato di una seance per un cane che non e del chiamante;</li>
 *   <li>socio ACTIVE (422) — idoneita del richiedente;</li>
 *   <li>seance OPEN (422) e</li>
 *   <li>seance non passata (422) — fatti statici della seance;</li>
 *   <li>eta idonea alla data del corso (422) e</li>
 *   <li>competenze richieste possedute (422) — idoneita cane/corso;</li>
 *   <li>non gia iscritto (409, duplicato);</li>
 *   <li>posti disponibili (422, seance piena) — <b>per ultimo</b>: e il controllo conteso,
 *       valutato sotto lock pessimistico dal {@link ReservationService}, cosi tutte le
 *       validazioni deterministiche e piu economiche rifiutano prima.</li>
 * </ol>
 */
@Component
public class BookingPolicy {

    /**
     * @param confirmedCount   numero di prenotazioni CONFIRMED gia presenti sul corso
     * @param alreadyConfirmed vero se questo cane e gia CONFIRMED su questo corso (duplicato)
     * @param dogSkillIds      id delle Skill effettivamente acquisite dal cane
     * @param today            data di riferimento per "seance passata" (iniettata per purezza/test)
     * @return {@link Optional#empty()} se la prenotazione e accettata, altrimenti il motivo di rifiuto
     */
    public Optional<BookingRejectionReason> evaluate(Course course, Dog dog, Member requester,
                                                     long confirmedCount, boolean alreadyConfirmed,
                                                     Set<Integer> dogSkillIds, LocalDate today) {
        // 1. Proprieta (anti-IDOR): il cane deve appartenere al richiedente ricavato dal JWT.
        if (!dog.isOwnedBy(requester)) {
            return Optional.of(BookingRejectionReason.DOG_NOT_OWNED);
        }
        // 2. Socio ACTIVE: SUSPENDED/BANNED non possono prenotare.
        if (requester.getMemberStatus() != MemberStatus.ACTIVE) {
            return Optional.of(BookingRejectionReason.MEMBER_NOT_ACTIVE);
        }
        // 3. Seance aperta alle prenotazioni.
        if (course.getCourseStatus() != CourseStatus.OPEN) {
            return Optional.of(BookingRejectionReason.COURSE_NOT_OPEN);
        }
        // 4. Seance non nel passato.
        if (course.getDate().isBefore(today)) {
            return Optional.of(BookingRejectionReason.COURSE_IN_PAST);
        }
        // 5. Eta idonea ALLA DATA DEL CORSO (in mesi). ageMax null = nessun limite superiore.
        if (!isAgeEligible(dog, course)) {
            return Optional.of(BookingRejectionReason.AGE_NOT_ELIGIBLE);
        }
        // 6. Il cane possiede tutte le competenze richieste dal CourseType.
        Set<Integer> requiredSkillIds = course.getCourseType().getRequiredSkills().stream()
                .map(Skill::getId)
                .collect(Collectors.toSet());
        if (!dogSkillIds.containsAll(requiredSkillIds)) {
            return Optional.of(BookingRejectionReason.MISSING_REQUIRED_SKILLS);
        }
        // 7. Duplicato: stesso cane gia CONFIRMED sulla stessa seance.
        if (alreadyConfirmed) {
            return Optional.of(BookingRejectionReason.DUPLICATE);
        }
        // 8. Posti disponibili: solo i CONFIRMED occupano (minParticipants e informativo).
        if (confirmedCount >= course.getMaxParticipants()) {
            return Optional.of(BookingRejectionReason.COURSE_FULL);
        }
        return Optional.empty();
    }

    /**
     * Idoneita d'eta: eta del cane in mesi <b>alla data del corso</b> (da {@code dateOfBirth}),
     * confrontata con la fascia del CourseType. {@code ageMax == null} = band aperto (nessun
     * limite superiore, es. Adulte 24+): idoneo per ogni eta &ge; ageMin.
     */
    private boolean isAgeEligible(Dog dog, Course course) {
        CourseType type = course.getCourseType();
        long ageInMonths = ChronoUnit.MONTHS.between(dog.getDateOfBirth(), course.getDate());
        boolean aboveMin = ageInMonths >= type.getAgeMin();
        boolean belowMax = type.getAgeMax() == null || ageInMonths <= type.getAgeMax();
        return aboveMin && belowMax;
    }
}
