package com.app.meridian.feePayment.services;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.auditLog.services.AuditTrail;
import com.app.meridian.feePayment.FeePayment;
import com.app.meridian.feePayment.FeePaymentEvents;
import com.app.meridian.feePayment.FeePaymentRepository;
import com.app.meridian.feePayment.dto.FeePaymentRequestDTO;
import com.app.meridian.feePayment.utils.FeePaymentMapper;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.term.Term;
import com.app.meridian.student.Student;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;
import com.app.meridian.schoolSettings.services.ModuleGate;

/** Records a payment; disabled (404) when the fees module is off. */
@Service
@RequiredArgsConstructor
public class RecordFeePayment {

    private final ModuleGate moduleGate;
    private final EntityResolver entityResolver;
    private final FeePaymentRepository feePaymentRepository;
    private final FeePaymentEvents feePaymentEvents;
    private final FeePaymentMapper feePaymentMapper;
    private final AuditTrail auditTrail;
    private final FeeBalances feeBalances;
    private final com.app.meridian.realtime.RealtimeHub realtimeHub;
    private final com.app.meridian.feePayment.FeePlanRepository feePlanRepository;

    /** In single/double/triple payments, the first payment must be at least this share of the fee. */
    @org.springframework.beans.factory.annotation.Value("${meridian.fees.first-instalment-percent:50}")
    private int firstInstalmentPercent;

    /**
     * The student pays the term in 1, 2 or 3 payments, chosen with the first payment and fixed after.
     * Single: pay it all. Double / triple: the first payment is the biggest (a minimum share of the fee)
     * and the last one must clear the balance. Clearing the balance early is always allowed.
     */
    private void enforcePlan(Student student, Term term, java.math.BigDecimal expected,
            java.math.BigDecimal balance, java.math.BigDecimal amount, Integer requestedPlan) {
        int plan = checkPlan(student, term, expected, balance, amount, requestedPlan);
        rememberPlan(student, term, plan);
    }

    /**
     * Applies the plan rules without saving anything and returns the plan that applies. Used by the
     * admin form and, before the student is sent to Paystack, by online payment.
     */
    int checkPlan(Student student, Term term, java.math.BigDecimal expected,
            java.math.BigDecimal balance, java.math.BigDecimal amount, Integer requestedPlan) {
        int made = feePaymentRepository.findByStudentIdAndTermId(student.getId(), term.getId()).size();
        var existing = feePlanRepository.findByStudentIdAndTermId(student.getId(), term.getId());
        int plan;
        if (existing.isPresent()) {
            plan = existing.get().getInstalments();
        } else {
            plan = requestedPlan == null ? 1 : requestedPlan;
            if (plan < 1 || plan > 3) {
                throw new BadRequestException("Choose a single, double or triple payment (1, 2 or 3)");
            }
            if (made > 0) {
                plan = 3; // older payments with no chosen plan: allow the longest plan
            }
        }
        if (amount.compareTo(balance) == 0) {
            return plan; // clearing the balance is always fine
        }
        if (plan == 1) {
            throw new BadRequestException("A single payment must be the full balance of " + balance.toPlainString());
        }
        if (made == 0) {
            java.math.BigDecimal minimum = expected.multiply(java.math.BigDecimal.valueOf(firstInstalmentPercent))
                    .divide(java.math.BigDecimal.valueOf(100), 2, java.math.RoundingMode.CEILING);
            if (amount.compareTo(minimum) < 0) {
                throw new BadRequestException("The first payment must be at least " + firstInstalmentPercent
                        + "% of the fee (" + minimum.toPlainString() + ")");
            }
        } else if (made >= plan - 1) {
            throw new BadRequestException("This is payment " + (made + 1) + " of " + plan
                    + ", so it must clear the balance of " + balance.toPlainString());
        }
        return plan;
    }

    private void rememberPlan(Student student, Term term, int plan) {
        if (feePlanRepository.findByStudentIdAndTermId(student.getId(), term.getId()).isEmpty()) {
            var created = new com.app.meridian.feePayment.FeePlan();
            created.setStudent(student);
            created.setTerm(term);
            created.setInstalments(plan);
            feePlanRepository.save(created);
        }
    }

    /**
     * Records a payment that Paystack has already confirmed. The money is taken, so the plan rules are
     * not applied again (they were checked before the student was sent to pay); the plan is remembered.
     */
    @Transactional
    public FeePayment recordConfirmedOnline(Student student, Term term, java.math.BigDecimal amount,
            String reference, int plan) {
        rememberPlan(student, term, plan);
        FeePayment payment = new FeePayment();
        payment.setStudent(student);
        payment.setTerm(term);
        payment.setAmount(amount);
        payment.setPaidOn(LocalDate.now());
        payment.setReference(reference);
        FeePayment saved = feePaymentRepository.save(payment);
        feePaymentEvents.broadcastCreated(feePaymentMapper.toResponse(saved));
        auditTrail.record("FEE_PAYMENT_ONLINE", "FeePayment", saved.getId(),
                "Paystack payment of " + amount + " for " + student.getStudentNo());
        announce(saved);
        return saved;
    }

    @Transactional
    public FeePayment record(FeePaymentRequestDTO request) {
        moduleGate.requireFees();
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonNull(request.studentId(), "Student");
        ValidationUtils.requireNonNull(request.termId(), "Term");
        java.math.BigDecimal amount = ValidationUtils.requireMoney(request.amount(), "Amount");
        ValidationUtils.requireNonBlank(request.reference(), "Payment reference");
        Student student = entityResolver.resolveStudent(request.studentId());
        Term term = entityResolver.resolveTerm(request.termId());
        // part payments are welcome; paying more than what is still owed is not
        feeBalances.forStudent(student, term).ifPresent(position -> {
            if (position.expected() == null) {
                return; // no fee set for this class level yet: nothing to measure against
            }
            if (position.balance().signum() == 0) {
                throw new ConflictException("This student has already paid in full for this term");
            }
            if (amount.compareTo(position.balance()) > 0) {
                throw new BadRequestException("The amount is more than the outstanding balance of "
                        + position.balance().toPlainString());
            }
            enforcePlan(student, term, position.expected(), position.balance(), amount, request.instalments());
        });
        if (feePaymentRepository.existsByReferenceIgnoreCase(request.reference().trim())) {
            throw new ConflictException("A payment with this reference has already been recorded");
        }
        FeePayment payment = new FeePayment();
        payment.setStudent(student);
        payment.setTerm(term);
        payment.setAmount(amount);
        payment.setPaidOn(request.paidOn() == null ? LocalDate.now() : request.paidOn());
        payment.setReference(request.reference().trim());
        FeePayment saved = feePaymentRepository.save(payment);
        feePaymentEvents.broadcastCreated(feePaymentMapper.toResponse(saved));
        auditTrail.record("FEE_PAYMENT_RECORDED", "FeePayment", saved.getId(),
                "Payment of " + saved.getAmount() + " for " + student.getStudentNo());
        announce(saved);
        return saved;
    }

    /** Live update: the student's balance and history change, and the bursar's totals with them. */
    private void announce(FeePayment saved) {
        var event = java.util.Map.of("studentId", saved.getStudent().getId(), "termId", saved.getTerm().getId(),
                "amount", saved.getAmount(), "reference", saved.getReference());
        realtimeHub.sendToUser(saved.getStudent().getUser().getId(), "fee-payment", event);
        // only the admins of the student's own branch (and superadmins) hear about it
        realtimeHub.sendToRole(com.app.meridian.user.enums.Role.ADMIN,
                saved.getStudent().getUser().getBranchId(), "fee-payment", event);
    }
}
