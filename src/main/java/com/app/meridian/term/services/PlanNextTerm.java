package com.app.meridian.term.services;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.config.SchoolCalendar;
import com.app.meridian.term.Term;
import com.app.meridian.term.TermRepository;
import com.app.meridian.term.dto.TermPlanDTO;
import com.app.meridian.term.enums.TermName;

import lombok.RequiredArgsConstructor;

/**
 * Decides which term comes next. The order is fixed (First, Second, Third), so the term is worked
 * out, never typed. Only the session is a human decision, and only when the third term has ended.
 */
@Service
@RequiredArgsConstructor
public class PlanNextTerm {

    private final TermRepository termRepository;
    private final AcademicSessionRepository sessionRepository;
    private final SchoolCalendar schoolCalendar;

    @Transactional(readOnly = true)
    public TermPlanDTO plan() {
        Term active = termRepository.findByIsActiveTrue().orElse(null);
        AcademicSession session = active != null ? active.getSession() : currentSession();

        TermName next;
        boolean newSession;
        if (active != null) {
            TermName after = successor(active.getName());
            newSession = after == null;          // the third term is over: a new session has to start
            next = newSession ? TermName.FIRST : after;
        } else {
            next = TermName.FIRST;               // nothing has started yet
            newSession = session == null;        // ...in an existing session, or in a brand new one
        }
        AcademicSession basis = session;
        LocalDate start = basis != null
                ? basis.getStartDate().plusYears(1)
                : defaultStart(schoolCalendar.today());
        LocalDate end = basis != null ? basis.getEndDate().plusYears(1) : start.plusYears(1).minusMonths(2);
        String label = start.getYear() + "/" + (start.getYear() + 1);

        return new TermPlanDTO(
                active == null ? null : active.getId(),
                active == null ? null : active.getName(),
                session == null ? null : session.getId(),
                session == null ? null : session.getLabel(),
                next,
                newSession,
                newSession || session == null ? null : session.getLabel(),
                newSession ? label : null,
                newSession ? start : null,
                newSession ? end : null);
    }

    /** The term after {@code name} within a session, or null after the third. */
    public static TermName successor(TermName name) {
        return switch (name) {
            case FIRST -> TermName.SECOND;
            case SECOND -> TermName.THIRD;
            case THIRD -> null;
        };
    }

    private AcademicSession currentSession() {
        return sessionRepository.findAll().stream()
                .filter(s -> Boolean.TRUE.equals(s.getIsCurrent()))
                .findFirst().orElse(null);
    }

    /** Nigerian sessions open around September: before August we are still in last year's session. */
    private LocalDate defaultStart(LocalDate today) {
        int year = today.getMonthValue() >= 8 ? today.getYear() : today.getYear() - 1;
        return LocalDate.of(year, 9, 1);
    }
}
