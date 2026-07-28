package org.mns.clubcaninbackend.security;

import org.junit.jupiter.api.Test;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ticket 11 — unit puro: il predicato di dominio vive sull'entita (Member.isBanned) e il wrapper
 * AppUserDetails.isEnabled() ne e il solo riflesso. Nessun contesto Spring.
 */
class AppUserDetailsBannedTest {

    private Member memberWith(MemberStatus status) {
        Member member = new Member();
        member.setMemberStatus(status);
        return member;
    }

    @Test
    void banned_is_disabled() {
        Member banned = memberWith(MemberStatus.BANNED);
        assertThat(banned.isBanned()).isTrue();
        assertThat(new AppUserDetails(banned).isEnabled()).isFalse();
    }

    @Test
    void active_is_enabled() {
        Member active = memberWith(MemberStatus.ACTIVE);
        assertThat(active.isBanned()).isFalse();
        assertThat(new AppUserDetails(active).isEnabled()).isTrue();
    }

    @Test
    void suspended_is_enabled() {
        Member suspended = memberWith(MemberStatus.SUSPENDED);
        assertThat(suspended.isBanned()).isFalse();
        assertThat(new AppUserDetails(suspended).isEnabled()).isTrue();
    }
}
