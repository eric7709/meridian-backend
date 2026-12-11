package com.app.meridian.feePayment.services;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.classroom.enums.Level;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.feePayment.FeePaymentRepository;
import com.app.meridian.feePayment.FeeStructure;
import com.app.meridian.feePayment.FeeStructureRepository;
import com.app.meridian.feePayment.dto.FeeBalanceDTO;
import com.app.meridian.student.Student;
import com.app.meridian.student.enums.StudentStatus;
import com.app.meridian.term.Term;

import lombok.RequiredArgsConstructor;

/**
 * Works out what each student owes, has paid and still owes for a term.
 *
 * <p>
 * Who is expected to pay: active students enrolled in the term's session. What
 * they owe: the fee
 * set for their class level in that term. Several part payments simply add up.
 */
@Component
@RequiredArgsConstructor
public class FeeBalances {

    public static final String PAID = "PAID";
    public static final String PART_PAID = "PART_PAID";
    public static final String UNPAID = "UNPAID";
    public static final String NO_FEE = "NO_FEE";

    private final EnrollmentRepository enrollmentRepository;
    private final FeeStructureRepository feeStructureRepository;
    private final FeePaymentRepository feePaymentRepository;
    private final com.app.meridian.feePayment.FeePlanRepository feePlanRepository;

    /**
     * Everyone expected to pay for the term, optionally narrowed to one class,
     * ordered by name.
     */
    @Transactional(readOnly = true)
    public List<FeeBalanceDTO> forTerm(Term term, Long classId) {
        Map<String, BigDecimal> fees = feesByLevel(term.getId());
        Map<Long, BigDecimal> paidByStudent = new HashMap<>();
        Map<Long, Integer> countByStudent = new HashMap<>();
        for (Object[] row : feePaymentRepository.sumByStudentForTerm(term.getId())) {
            paidByStudent.put((Long) row[0], (BigDecimal) row[1]);
            countByStudent.put((Long) row[0], ((Long) row[2]).intValue());
        }
        Map<Long, Integer> plans = new HashMap<>();
        feePlanRepository.findByTermId(term.getId())
                .forEach(p -> plans.put(p.getStudent().getId(), p.getInstalments()));
        List<FeeBalanceDTO> rows = new ArrayList<>();
        for (Enrollment enrollment : enrollmentRepository.findBySessionId(term.getSession().getId())) {
            Student student = enrollment.getStudent();
            ClassRoom classRoom = enrollment.getClassRoom();
            if (student.getStatus() != StudentStatus.ACTIVE) {
                continue;
            }
            if (classId != null && !classId.equals(classRoom.getId())) {
                continue;
            }
            rows.add(row(student, classRoom, term, fees.get(classRoom.getBranchId() + ":" + classRoom.getLevel()),
                    paidByStudent.getOrDefault(student.getId(), BigDecimal.ZERO),
                    plans.get(student.getId()), countByStudent.getOrDefault(student.getId(), 0)));
        }
        rows.sort(Comparator.comparing(FeeBalanceDTO::studentName, String.CASE_INSENSITIVE_ORDER));
        return rows;
    }

    /**
     * One student's position, or empty when they have no enrolment in the term's
     * session.
     */
    @Transactional(readOnly = true)
    public Optional<FeeBalanceDTO> forStudent(Student student, Term term) {
        return enrollmentRepository.findByStudentIdAndSessionId(student.getId(), term.getSession().getId())
                .map(enrollment -> {
                    ClassRoom classRoom = enrollment.getClassRoom();
                    BigDecimal expected = feeStructureRepository
                            .findByTermIdAndLevelAndBranchId(term.getId(), classRoom.getLevel(),
                                    classRoom.getBranchId())
                            .map(FeeStructure::getAmount).orElse(null);
                    BigDecimal paid = feePaymentRepository.sumForStudentAndTerm(student.getId(), term.getId());
                    Integer plan = feePlanRepository.findByStudentIdAndTermId(student.getId(), term.getId())
                            .map(p -> p.getInstalments()).orElse(null);
                    int made = feePaymentRepository.findByStudentIdAndTermId(student.getId(), term.getId()).size();
                    return row(student, classRoom, term, expected, paid == null ? BigDecimal.ZERO : paid, plan, made);
                });
    }

    private Map<String, BigDecimal> feesByLevel(Long termId) {
        Map<String, BigDecimal> fees = new HashMap<>();
        feeStructureRepository.findByTermId(termId)
                .forEach(fee -> fees.put(fee.getBranchId() + ":" + fee.getLevel(), fee.getAmount()));
        return fees;
    }

    private FeeBalanceDTO row(Student student, ClassRoom classRoom, Term term, BigDecimal expected, BigDecimal paid,
            Integer plan, int made) {
        BigDecimal balance = expected == null ? null : expected.subtract(paid).max(BigDecimal.ZERO);
        String status;
        if (expected == null) {
            status = NO_FEE;
        } else if (paid.compareTo(expected) >= 0) {
            status = PAID;
        } else if (paid.signum() > 0) {
            status = PART_PAID;
        } else {
            status = UNPAID;
        }
        return new FeeBalanceDTO(student.getId(), student.getUser().getFullName(), student.getStudentNo(),
                classRoom.getId(), classRoom.getName(), classRoom.getLevel().name(), term.getId(),
                expected, paid, balance, status, plan, made);
    }
}
