package com.app.meridian.resultSheet.services;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.term.Term;
import com.app.meridian.auditLog.services.AuditTrail;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.staff.Staff;
import com.app.meridian.resultSheet.ResultSheet;
import com.app.meridian.resultSheet.ResultSheetEvents;
import com.app.meridian.resultSheet.ResultSheetRepository;
import com.app.meridian.score.ScoreRepository;
import com.app.meridian.resultSheet.enums.ResultSheetStatus;
import com.app.meridian.resultSheet.utils.ResultSheetMapper;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** Submitting requires at least one scored student; students who did not sit the exam may stay unscored. */
@Service
@RequiredArgsConstructor
public class SubmitResultSheet {

    private final ResultSheetRepository resultSheetRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ScoreRepository scoreRepository;
    private final ResultSheetEvents resultSheetEvents;
    private final ResultSheetMapper resultSheetMapper;
    private final ResultVisibilityGate visibilityGate;
    private final CreateResultSheet createResultSheet;
    private final AuditTrail auditTrail;

    @Transactional
    public ResultSheet submit(Long id) {
        ValidationUtils.requireNonNull(id, "Result sheet ID");
        ResultSheet sheet = resultSheetRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Result sheet not found"));
        createResultSheet.requireOwner(sheet.getAssignment());
        Term term = sheet.getTerm();
        visibilityGate.requireSubmittable(term);
        if (sheet.getStatus() != ResultSheetStatus.DRAFT && sheet.getStatus() != ResultSheetStatus.REJECTED) {
            throw new BadRequestException("Only a draft or rejected sheet can be submitted");
        }
        List<Enrollment> roster = enrollmentRepository.findByClassRoomIdAndSessionId(
                sheet.getAssignment().getClassRoom().getId(), term.getSession().getId());
        if (roster.isEmpty()) {
            throw new BadRequestException("This class has no students enrolled for the session");
        }
        Set<Long> marked = scoreRepository.findBySheetId(id).stream()
                .filter(score -> score.getTotal() != null)
                .map(score -> score.getStudent().getId())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        // Not every student sits every exam, so a sheet only needs at least one scored student.
        // Students without a score are simply left out of this subject (and its term average).
        int scored = marked.size();
        if (scored == 0) {
            throw new BadRequestException("Enter and save at least one student's score before submitting");
        }
        int notScored = roster.size() - (int) roster.stream()
                .filter(enrollment -> marked.contains(enrollment.getStudent().getId()))
                .count();
        Staff me = sheet.getSubmittedBy();
        sheet.setStatus(ResultSheetStatus.PENDING);
        sheet.setSubmittedAt(LocalDateTime.now());
        sheet.setRejectionReason(null);
        if (me == null) {
            sheet.setSubmittedBy(sheet.getAssignment().getTeacher());
        }
        ResultSheet saved = resultSheetRepository.save(sheet);
        resultSheetEvents.broadcastUpdated(resultSheetMapper.toResponse(saved));
        auditTrail.record("RESULT_SHEET_SUBMITTED", "ResultSheet", saved.getId(),
                "Submitted " + saved.getCode() + " for review (" + scored + " scored, "
                        + notScored + " not scored)");
        return saved;
    }
}
