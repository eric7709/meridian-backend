package com.app.meridian.feePayment.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.feePayment.dto.FeeBalanceDTO;
import com.app.meridian.schoolSettings.services.ModuleGate;
import com.app.meridian.security.SecurityUtils;
import com.app.meridian.student.Student;
import com.app.meridian.student.services.GetCurrentStudent;
import com.app.meridian.term.Term;
import com.app.meridian.term.services.GetActiveTerm;
import com.app.meridian.utils.EntityResolver;

import lombok.RequiredArgsConstructor;

/** One student's balance for a term (the active term by default). Students only ever see their own. */
@Service
@RequiredArgsConstructor
public class GetStudentFeeBalance {

    private final ModuleGate moduleGate;
    private final EntityResolver entityResolver;
    private final GetCurrentStudent getCurrentStudent;
    private final GetActiveTerm getActiveTerm;
    private final FeeBalances feeBalances;

    @Transactional(readOnly = true)
    public FeeBalanceDTO get(Long studentId, Long termId) {
        moduleGate.requireFees();
        boolean isStudent = SecurityUtils.principal().isStudent();
        Student student = isStudent || studentId == null
                ? getCurrentStudent.get()
                : entityResolver.resolveStudent(studentId);
        Term term = termId == null ? getActiveTerm.get() : entityResolver.resolveTerm(termId);
        return feeBalances.forStudent(student, term)
                .orElseThrow(() -> new NotFoundException(
                        "This student is not enrolled in the session of the selected term"));
    }
}
