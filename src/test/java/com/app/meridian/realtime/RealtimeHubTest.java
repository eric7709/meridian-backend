package com.app.meridian.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.app.meridian.user.enums.Role;

/** Who hears an admin-role live event: only admins of that branch, plus unrestricted (superadmin) streams. */
class RealtimeHubTest {

    @Test
    void adminsOfTheEventsBranchAreReached() {
        assertThat(RealtimeHub.reachesRole(Role.ADMIN, 3, Role.ADMIN, 3L)).isTrue();
    }

    @Test
    void adminsOfAnotherBranchAreNot() {
        assertThat(RealtimeHub.reachesRole(Role.ADMIN, 4, Role.ADMIN, 3L)).isFalse();
    }

    @Test
    void anUnrestrictedSuperadminStreamHearsEveryBranch() {
        assertThat(RealtimeHub.reachesRole(Role.ADMIN, 0, Role.ADMIN, 3L)).isTrue();
    }

    @Test
    void aUserWithNoBranchHearsNothing() {
        assertThat(RealtimeHub.reachesRole(Role.ADMIN, -1, Role.ADMIN, 3L)).isFalse();
    }

    @Test
    void anEventWithNoBranchReachesOnlyUnrestrictedStreams() {
        assertThat(RealtimeHub.reachesRole(Role.ADMIN, 3, Role.ADMIN, null)).isFalse();
        assertThat(RealtimeHub.reachesRole(Role.ADMIN, 0, Role.ADMIN, null)).isTrue();
    }

    @Test
    void otherRolesAreNotReached() {
        assertThat(RealtimeHub.reachesRole(Role.TEACHER, 3, Role.ADMIN, 3L)).isFalse();
    }

    @Test
    void aSchoolWideEventForSeveralRolesReachesThoseRolesInEveryBranch() {
        var roles = java.util.EnumSet.of(Role.TEACHER, Role.ADMIN);
        assertThat(RealtimeHub.reachesRoles(Role.TEACHER, 3, roles, null)).isTrue();
        assertThat(RealtimeHub.reachesRoles(Role.ADMIN, 4, roles, null)).isTrue();
        assertThat(RealtimeHub.reachesRoles(Role.STUDENT, 3, roles, null)).isFalse();
    }

    @Test
    void aBranchEventForSeveralRolesStaysInThatBranch() {
        var roles = java.util.EnumSet.of(Role.TEACHER, Role.ADMIN);
        assertThat(RealtimeHub.reachesRoles(Role.TEACHER, 3, roles, 3L)).isTrue();
        assertThat(RealtimeHub.reachesRoles(Role.TEACHER, 4, roles, 3L)).isFalse();
        assertThat(RealtimeHub.reachesRoles(Role.ADMIN, 0, roles, 3L)).isTrue();
        assertThat(RealtimeHub.reachesRoles(Role.STUDENT, 3, roles, 3L)).isFalse();
    }
}
