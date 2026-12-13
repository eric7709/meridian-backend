package com.app.meridian.dashboard.dto;

import java.time.LocalDate;

/**
 * What the dashboard was asked to show, exactly as it arrived on the request.
 *
 * <p>
 * {@code session} and {@code term} are either a numeric id, the word {@code all}, or absent. Absent on
 * <em>every</em> field means "no filter chosen": the dashboard falls back to the current term, which is
 * how it behaved before filters existed (the admin profile and older clients still call it that way).
 * As soon as any field is sent, an absent session/term means "all".
 */
public record DashboardFilter(String session, String term, LocalDate from, LocalDate to) {

    public static DashboardFilter none() {
        return new DashboardFilter(null, null, null, null);
    }

    public boolean isEmpty() {
        return blank(session) && blank(term) && from == null && to == null;
    }

    static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
