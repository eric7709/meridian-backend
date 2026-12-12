package com.app.meridian.term.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.term.Term;
import com.app.meridian.term.TermRepository;
import com.app.meridian.term.enums.TermName;

import lombok.RequiredArgsConstructor;

/**
 * Gives a session all three of its terms up front, so the year's fees can be set at the start.
 *
 * <p>The terms are created "not started": not active, teachers cannot submit results, students cannot
 * see anything and the term is locked. {@link StartNextTerm} opens each one in turn (it reuses the
 * term that already exists), so nothing else about how terms begin changes.
 */
@Service
@RequiredArgsConstructor
public class CreateSessionTerms {

    private final TermRepository termRepository;

    /** Creates whichever of First, Second and Third the session does not have yet. Safe to call twice. */
    @Transactional
    public List<Term> ensureAll(AcademicSession session) {
        List<Term> created = new ArrayList<>();
        for (TermName name : TermName.values()) {
            if (termRepository.existsBySessionIdAndName(session.getId(), name)) {
                continue;
            }
            Term term = new Term();
            term.setSession(session);
            term.setName(name);
            term.setIsActive(false);
            term.setAllowTeacherSubmission(false);
            term.setAllowStudentView(false);
            term.setIsLocked(true);
            created.add(termRepository.save(term));
        }
        return created;
    }
}
