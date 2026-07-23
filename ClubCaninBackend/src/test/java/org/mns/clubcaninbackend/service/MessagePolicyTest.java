package org.mns.clubcaninbackend.service;

import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MessageThread;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test puri (niente Spring, niente DB) della regola d'accesso della messaggistica:
 * <b>matrice destinatari</b> + canonicita' admin + <b>B1</b> (scoping coach in apertura)
 * ({@link MessagePolicy#evaluateStart}) e <b>partecipazione</b> ({@link MessagePolicy#evaluateAccess}).
 * Ogni test isola un caso.
 */
class MessagePolicyTest {

    private static final int CANONICAL_ADMIN_ID = 100;

    /** Nessun allievo raggiungibile: passato quando il caller non e' coach (fatto ignorato dalla matrice). */
    private static final Set<Integer> NO_PUPILS = Set.of();

    private final MessagePolicy policy = new MessagePolicy();

    // ---- attori di comodo ----

    private Member member(int id) {
        Member m = new Member();
        m.setId(id);
        m.setIsAdmin(false);
        return m;
    }

    private Coach coach(int id) {
        Coach c = new Coach();
        c.setId(id);
        c.setIsAdmin(false);
        return c;
    }

    /** Admin = bare AppUser con isAdmin=true (come nel seed). */
    private AppUser admin(int id) {
        AppUser a = new AppUser();
        a.setId(id);
        a.setIsAdmin(true);
        return a;
    }

    private MessageThread threadOf(AppUser low, AppUser high) {
        MessageThread t = new MessageThread();
        t.setUserLow(low);
        t.setUserHigh(high);
        return t;
    }

    // ---- evaluateStart: matrice destinatari ----

    @Test
    void member_to_coach_is_allowed() {
        assertThat(policy.evaluateStart(member(1), coach(2), CANONICAL_ADMIN_ID, NO_PUPILS)).isEmpty();
    }

    @Test
    void member_to_canonical_admin_is_allowed() {
        assertThat(policy.evaluateStart(member(1), admin(CANONICAL_ADMIN_ID), CANONICAL_ADMIN_ID, NO_PUPILS))
                .isEmpty();
    }

    @Test
    void member_to_other_member_is_rejected() {
        assertThat(policy.evaluateStart(member(1), member(2), CANONICAL_ADMIN_ID, NO_PUPILS))
                .contains(MessageRejectionReason.RECIPIENT_NOT_ALLOWED);
    }

    @Test
    void member_to_non_canonical_admin_is_rejected() {
        assertThat(policy.evaluateStart(member(1), admin(101), CANONICAL_ADMIN_ID, NO_PUPILS))
                .contains(MessageRejectionReason.RECIPIENT_NOT_ALLOWED);
    }

    @Test
    void member_to_nonexistent_recipient_is_rejected() {
        assertThat(policy.evaluateStart(member(1), null, CANONICAL_ADMIN_ID, NO_PUPILS))
                .contains(MessageRejectionReason.RECIPIENT_NOT_ALLOWED);
    }

    @Test
    void anyone_to_self_is_rejected() {
        Coach c = coach(5);
        assertThat(policy.evaluateStart(c, c, CANONICAL_ADMIN_ID, Set.of(5)))
                .contains(MessageRejectionReason.RECIPIENT_NOT_ALLOWED);
    }

    @Test
    void admin_to_member_is_allowed() {
        assertThat(policy.evaluateStart(admin(CANONICAL_ADMIN_ID), member(2), CANONICAL_ADMIN_ID, NO_PUPILS))
                .isEmpty();
    }

    // ---- evaluateStart: B1, scoping coach in apertura ----

    @Test
    void coach_to_own_pupil_is_allowed() {
        assertThat(policy.evaluateStart(coach(1), member(2), CANONICAL_ADMIN_ID, Set.of(2))).isEmpty();
    }

    @Test
    void coach_to_member_who_is_not_a_pupil_is_rejected() {
        assertThat(policy.evaluateStart(coach(1), member(2), CANONICAL_ADMIN_ID, Set.of(7)))
                .contains(MessageRejectionReason.RECIPIENT_NOT_ALLOWED);
    }

    @Test
    void coach_to_coach_is_allowed() {
        assertThat(policy.evaluateStart(coach(1), coach(2), CANONICAL_ADMIN_ID, NO_PUPILS)).isEmpty();
    }

    @Test
    void coach_to_canonical_admin_is_allowed() {
        assertThat(policy.evaluateStart(coach(1), admin(CANONICAL_ADMIN_ID), CANONICAL_ADMIN_ID, NO_PUPILS))
                .isEmpty();
    }

    // ---- evaluateAccess: partecipazione ----

    @Test
    void participant_low_can_access() {
        Member m = member(1);
        assertThat(policy.evaluateAccess(m, threadOf(m, coach(2)))).isEmpty();
    }

    @Test
    void participant_high_can_access() {
        Coach c = coach(2);
        assertThat(policy.evaluateAccess(c, threadOf(member(1), c))).isEmpty();
    }

    @Test
    void stranger_cannot_access() {
        assertThat(policy.evaluateAccess(member(9), threadOf(member(1), coach(2))))
                .contains(MessageRejectionReason.NOT_A_PARTICIPANT);
    }
}
