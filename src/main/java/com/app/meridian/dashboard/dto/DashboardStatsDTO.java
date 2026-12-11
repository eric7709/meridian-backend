package com.app.meridian.dashboard.dto;

/**
 * Everything the four cards on the admin dashboard need, in one response.
 *
 * <p>
 * One block per card rather than a flat bag of numbers, so the frontend can bind each card to its
 * own object and the meaning of a field never depends on its neighbours.
 *
 * @param students Total students, and how many were enrolled in the current session (the "+12 this
 *                 term" subtitle). Without a current session the second number is 0, not an error.
 * @param staff    Total staff, and how many are on approved leave that covers today.
 * @param fees     Totals for the current term (or all time when no term is set). {@code enabled} is
 *                 false when the fees module is switched off in settings — the card is then hidden
 *                 instead of the whole dashboard failing. {@code target} and {@code percentOfTarget}
 *                 are null unless a target is configured, because nothing in the schema stores an
 *                 expected amount.
 * @param classes  Classes in the current session, and how many of them still have no form teacher
 *                 (the "all teachers assigned" subtitle).
 */
public record DashboardStatsDTO(
        StudentsCard students,
        StaffCard staff,
        FeesCard fees,
        ClassesCard classes) {

    public record StudentsCard(long total, long newInCurrentSession) {
    }

    public record StaffCard(long total, long onLeave) {
    }

    public record FeesCard(
            boolean enabled,
            java.math.BigDecimal collected,
            long payments,
            long studentsPaid,
            java.math.BigDecimal target,
            Double percentOfTarget) {
    }

    public record ClassesCard(long total, long withoutFormTeacher) {
    }
}
