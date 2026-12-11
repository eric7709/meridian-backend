package com.app.meridian.term.dto;

import java.time.LocalDate;
import com.app.meridian.term.enums.TermName;

/**
 * What "start the next term" would do right now, so the screen can show it before anyone clicks.
 *
 * @param nextTermName     the term that would start; always set
 * @param needsNewSession  true after the third term: the next term is First term of a new session, and
 *                         the admin must supply the session
 * @param suggested*       a starting point for the new session's form; the admin can change all of it
 */
public record TermPlanDTO(
        Long currentTermId,
        TermName currentTermName,
        Long currentSessionId,
        String currentSessionLabel,
        TermName nextTermName,
        boolean needsNewSession,
        String targetSessionLabel,
        String suggestedSessionLabel,
        LocalDate suggestedStartDate,
        LocalDate suggestedEndDate) {
}
