package com.app.meridian.term.services;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.academicSession.dto.AcademicSessionRequestDTO;
import com.app.meridian.academicSession.services.CreateAcademicSession;
import com.app.meridian.auditLog.services.AuditTrail;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.schoolSettings.SchoolSettings;
import com.app.meridian.schoolSettings.SchoolSettingsRepository;
import com.app.meridian.term.Term;
import com.app.meridian.term.TermEvents;
import com.app.meridian.term.TermRepository;
import com.app.meridian.term.dto.NewSessionDTO;
import com.app.meridian.term.dto.StartTermRequestDTO;
import com.app.meridian.term.dto.TermPlanDTO;
import com.app.meridian.term.utils.TermMapper;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/**
 * Starts the next term in one step: works out which term is next, opens a new session only when the
 * third term is over, makes the new term the active one and closes the one before it.
 */
@Service
@RequiredArgsConstructor
public class StartNextTerm {

    private final PlanNextTerm planNextTerm;
    private final TermRepository termRepository;
    private final AcademicSessionRepository sessionRepository;
    private final CreateAcademicSession createAcademicSession;
    private final SchoolSettingsRepository schoolSettingsRepository;
    private final TermEvents termEvents;
    private final TermMapper termMapper;
    private final AuditTrail auditTrail;
    private final com.app.meridian.realtime.RealtimeHub realtimeHub;

    @Transactional
    @CacheEvict(cacheNames = {"activeTerm", "schoolSettings"}, allEntries = true)
    public Term start(StartTermRequestDTO request) {
        TermPlanDTO plan = planNextTerm.plan();
        NewSessionDTO newSession = request == null ? null : request.newSession();

        AcademicSession session;
        if (plan.needsNewSession()) {
            session = openNewSession(newSession);
        } else {
            if (newSession != null) {
                throw new BadRequestException("The current session carries on into "
                        + plan.nextTermName() + " term; a new session is only started after the third term");
            }
            session = sessionRepository.findById(plan.currentSessionId())
                    .orElseThrow(() -> new BadRequestException("There is no current academic session"));
        }

        // close whatever is open now: no more result uploads, locked, but students keep their old results
        for (Term open : termRepository.findAll()) {
            if (Boolean.TRUE.equals(open.getIsActive())) {
                open.setIsActive(false);
                open.setAllowTeacherSubmission(false);
                open.setIsLocked(true);
                termRepository.save(open);
            }
        }

        Long sessionId = session.getId();
        Term term = termRepository.findBySessionId(sessionId).stream()
                .filter(existing -> existing.getName() == plan.nextTermName())
                .findFirst()
                .orElseGet(() -> {
                    Term created = new Term();
                    created.setSession(session);
                    created.setName(plan.nextTermName());
                    created.setAllowStudentView(false);
                    return created;
                });
        term.setIsActive(true);
        term.setAllowTeacherSubmission(true);
        term.setIsLocked(false);
        if (term.getAllowStudentView() == null) {
            term.setAllowStudentView(false);
        }
        Term saved = termRepository.save(term);

        SchoolSettings settings = schoolSettingsRepository.findFirstByOrderByIdAsc().orElseGet(() -> {
            SchoolSettings created = new SchoolSettings();
            created.setName("Meridian");
            created.setDepartmentsEnabled(Boolean.TRUE);
            created.setFeesEnabled(Boolean.TRUE);
            return created;
        });
        settings.setCurrentTerm(saved);
        schoolSettingsRepository.save(settings);

        termEvents.broadcastUpdated(termMapper.toResponse(saved));
        realtimeHub.sendToAll("term-changed", java.util.Map.of("termId", saved.getId(),
                "name", saved.getName().name(), "session", session.getLabel()));
        auditTrail.record("TERM_STARTED", "Term", saved.getId(),
                saved.getName() + " term of " + session.getLabel() + " started");
        return saved;
    }

    private AcademicSession openNewSession(NewSessionDTO input) {
        if (input == null) {
            throw new BadRequestException("The third term is over, so the next term opens a new session. "
                    + "Enter the new session's label and dates.");
        }
        ValidationUtils.requireNonBlank(input.label(), "Session label");
        ValidationUtils.requireNonNull(input.startDate(), "Session start date");
        ValidationUtils.requireNonNull(input.endDate(), "Session end date");
        if (!input.endDate().isAfter(input.startDate())) {
            throw new BadRequestException("The session must end after it starts");
        }
        AcademicSession created = createAcademicSession.create(new AcademicSessionRequestDTO(
                input.label().trim(), input.startDate(), input.endDate(), true));
        // only one session is current
        for (AcademicSession other : sessionRepository.findAll()) {
            if (!other.getId().equals(created.getId()) && Boolean.TRUE.equals(other.getIsCurrent())) {
                other.setIsCurrent(false);
                sessionRepository.save(other);
            }
        }
        return created;
    }
}
