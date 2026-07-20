package org.mns.clubcaninbackend.service;

import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.CourseType;
import org.mns.clubcaninbackend.model.Dog;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.mns.clubcaninbackend.model.Skill;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test puri (niente Spring, niente DB) del componente metier centrale: la regola di
 * accettazione a 8 casi. Da uno scenario valido (happy path) si muta un solo fattore per volta,
 * cosi ogni test isola un unico motivo di rifiuto e verifica anche l'ordine di valutazione.
 */
class BookingPolicyTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 7, 13);
    private static final LocalDate COURSE_DATE = LocalDate.of(2026, 9, 1);

    private final BookingPolicy policy = new BookingPolicy();

    // ---- scenario valido di base (tutti i test partono da qui e mutano un solo fattore) ----

    private Member owner;   // richiedente/proprietario
    private Dog dog;
    private CourseType courseType;
    private Course course;
    private long confirmedCount = 2;
    private boolean alreadyConfirmed = false;
    private Set<Integer> dogSkillIds = Set.of();

    private void validScenario() {
        owner = new Member();
        owner.setId(1);
        owner.setMemberStatus(MemberStatus.ACTIVE);

        courseType = new CourseType();
        courseType.setAgeMin(6);
        courseType.setAgeMax(24);
        courseType.setRequiredSkills(Set.of());

        dog = new Dog();
        dog.setId(7);
        dog.setDateOfBirth(LocalDate.of(2025, 1, 1)); // 20 mesi alla data del corso: dentro [6, 24]
        dog.setOwner(owner);

        course = new Course();
        course.setId(1);
        course.setDate(COURSE_DATE);
        course.setCourseStatus(CourseStatus.OPEN);
        course.setMaxParticipants(5);
        course.setCourseType(courseType);
    }

    private Optional<BookingRejectionReason> evaluate() {
        return policy.evaluate(course, dog, owner, confirmedCount, alreadyConfirmed, dogSkillIds, TODAY);
    }

    // ---- successo ----

    @Test
    void valid_booking_is_accepted() {
        validScenario();
        assertThat(evaluate()).isEmpty();
    }

    // ---- gli 8 casi di rifiuto ----

    @Test
    void dog_not_owned_is_forbidden() {
        validScenario();
        Member other = new Member();
        other.setId(2);
        dog.setOwner(other);
        assertThat(evaluate()).contains(BookingRejectionReason.DOG_NOT_OWNED);
    }

    @Test
    void member_not_active_is_rejected() {
        validScenario();
        owner.setMemberStatus(MemberStatus.SUSPENDED);
        assertThat(evaluate()).contains(BookingRejectionReason.MEMBER_NOT_ACTIVE);
    }

    @Test
    void course_not_open_is_rejected() {
        validScenario();
        course.setCourseStatus(CourseStatus.CANCELLED);
        assertThat(evaluate()).contains(BookingRejectionReason.COURSE_NOT_OPEN);
    }

    @Test
    void course_in_past_is_rejected() {
        validScenario();
        course.setDate(LocalDate.of(2026, 1, 1)); // prima di TODAY, ma ancora OPEN
        assertThat(evaluate()).contains(BookingRejectionReason.COURSE_IN_PAST);
    }

    @Test
    void age_above_max_is_rejected() {
        validScenario();
        dog.setDateOfBirth(LocalDate.of(2020, 1, 1)); // ~80 mesi alla data del corso, > ageMax 24
        assertThat(evaluate()).contains(BookingRejectionReason.AGE_NOT_ELIGIBLE);
    }

    @Test
    void age_below_min_is_rejected() {
        validScenario();
        dog.setDateOfBirth(LocalDate.of(2026, 6, 1)); // ~3 mesi alla data del corso, < ageMin 6
        assertThat(evaluate()).contains(BookingRejectionReason.AGE_NOT_ELIGIBLE);
    }

    @Test
    void missing_required_skills_is_rejected() {
        validScenario();
        Skill obedience = new Skill();
        obedience.setId(99);
        courseType.setRequiredSkills(Set.of(obedience));
        dogSkillIds = Set.of(); // il cane non possiede la skill richiesta
        assertThat(evaluate()).contains(BookingRejectionReason.MISSING_REQUIRED_SKILLS);
    }

    @Test
    void duplicate_confirmed_is_rejected() {
        validScenario();
        alreadyConfirmed = true;
        assertThat(evaluate()).contains(BookingRejectionReason.DUPLICATE);
    }

    @Test
    void course_full_is_rejected() {
        validScenario();
        confirmedCount = 5; // == maxParticipants
        assertThat(evaluate()).contains(BookingRejectionReason.COURSE_FULL);
    }

    // ---- casi limite dell'eligibilita d'eta ----

    @Test
    void required_skills_present_is_accepted() {
        validScenario();
        Skill obedience = new Skill();
        obedience.setId(99);
        courseType.setRequiredSkills(Set.of(obedience));
        dogSkillIds = Set.of(99); // il cane possiede la skill richiesta
        assertThat(evaluate()).isEmpty();
    }

    @Test
    void null_age_max_means_no_upper_bound() {
        validScenario();
        courseType.setAgeMax(null);                    // band aperto (es. Adulte 24+)
        dog.setDateOfBirth(LocalDate.of(2015, 1, 1));  // molto vecchio: comunque idoneo
        assertThat(evaluate()).isEmpty();
    }
}
