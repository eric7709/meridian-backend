package com.app.meridian.term.services;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.config.SchoolCalendar;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Sessions made before every session got its three terms are completed on start-up: the current
 * session and any session that has not begun yet. Finished sessions are left as they were, since a
 * term that never ran has nothing to set fees for. Running it again changes nothing.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionTermsBackfill {

    private final AcademicSessionRepository sessionRepository;
    private final CreateSessionTerms createSessionTerms;
    private final SchoolCalendar schoolCalendar;

    @EventListener(ApplicationReadyEvent.class)
    public void run() {
        try {
            for (AcademicSession session : sessionRepository.findAll()) {
                boolean current = Boolean.TRUE.equals(session.getIsCurrent());
                boolean upcoming = session.getStartDate() != null && session.getStartDate().isAfter(schoolCalendar.today());
                if (!current && !upcoming) {
                    continue;
                }
                int added = createSessionTerms.ensureAll(session).size();
                if (added > 0) {
                    log.info("Added {} missing term(s) to session {}", added, session.getLabel());
                }
            }
        } catch (RuntimeException e) {
            // never stop the app from starting because of this
            log.warn("Could not complete the terms of existing sessions: {}", e.getMessage());
        }
    }
}
