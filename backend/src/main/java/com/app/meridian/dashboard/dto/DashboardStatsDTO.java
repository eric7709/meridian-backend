package com.app.meridian.dashboard.dto;

/**
 * Everything the four cards on the admin dashboard need, in one response.
 *
 * <p>
 * One block per card rather than a flat bag of numbers, so the frontend can bind each card to its
 * own object and the meaning of a field never depends on its neighbours.
 *
 * @param students Total students, and how many of them were enrolled inside the filter (the "+12
 *                 enrolled" subtitle). With nothing matching, the second number is 0, not an error.
 * @param staff    Total staff, and how many are on approved leave that overlaps the date range
 *                 (today, when no range is chosen).
 * @param fees     Totals for the chosen term / session / payment dates (all time when none is set). {@code enabled} is
 *                 false when the fees module is switched off in settings — the card is then hidden
 *                 instead of the whole dashboard failing. {@code target} and {@code percentOfTarget}
 *                 are null unless a target is configured, because nothing in the schema stores an
 *                 expected amount.
 * @param classes  Classes in scope, and how many of them still have no form teacher
 *                 (the "all teachers assigned" subtitle).
 * @param scope    The filter these numbers were computed for, after defaults were applied — so the
 *                 screen can show what it is looking at even when it sent no filter at all.
 */
public record DashboardStatsDTO(
        StudentsCard students,
        StaffCard staff,
        FeesCard fees,
        ClassesCard classes,
        Scope scope) {

    /** Resolved filter. A null id means "all"; null dates mean "no limit". */
    public record Scope(Long sessionId, Long termId, java.time.LocalDate from, java.time.LocalDate to) {
    }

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
