package com.app.meridian.feePayment.services;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.auditLog.services.AuditTrail;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.ForbiddenException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.feePayment.OnlineFeePayment;
import com.app.meridian.feePayment.OnlineFeePaymentRepository;
import com.app.meridian.feePayment.dto.OnlinePaymentInitRequestDTO;
import com.app.meridian.feePayment.dto.OnlinePaymentInitResponseDTO;
import com.app.meridian.feePayment.dto.OnlinePaymentResultDTO;
import com.app.meridian.feePayment.online.PaystackClient;
import com.app.meridian.schoolSettings.services.ModuleGate;
import com.app.meridian.security.SecurityUtils;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.student.services.GetCurrentStudent;
import com.app.meridian.term.Term;
import com.app.meridian.term.services.GetActiveTerm;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Paying school fees through Paystack.
 *
 * <p>1) {@link #start} checks the amount against the same plan rules as a payment at the school
 * (single / double / triple, first part at least half), saves a PENDING attempt and returns the
 * Paystack page to send the student to. 2) {@link #settle} runs when the student comes back, and
 * again from Paystack's webhook: it asks Paystack what really happened and, only on success with the
 * right amount, records the payment. The two can race, so the attempt row is locked and settling is
 * idempotent.
 *
 * <p>A student has at most one open checkout per term. Paystack cannot cancel a checkout, and one the
 * student walked away from reads as "abandoned" yet can still be paid, so a second checkout opened beside
 * it could be paid too and charge the student twice. {@link #start} therefore refuses while an earlier
 * checkout is open, and an "abandoned" one only counts as dead after {@code checkout-ttl-minutes}.
 * If a duplicate is still paid, {@link #settleLocked} records it, flags it for a refund and tells the student.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OnlineFeePayments {

    private final ModuleGate moduleGate;
    private final EntityResolver entityResolver;
    private final GetCurrentStudent getCurrentStudent;
    private final GetActiveTerm getActiveTerm;
    private final FeeBalances feeBalances;
    private final RecordFeePayment recordFeePayment;
    private final OnlineFeePaymentRepository attempts;
    private final PaystackClient paystack;
    private final StudentRepository students;
    private final AuditTrail auditTrail;

    @Value("${meridian.paystack.callback-url:http://localhost:3000/student/fees/callback}")
    private String callbackUrl;

    /** How long an "abandoned" checkout is still treated as payable before a new one may be opened. */
    @Value("${meridian.paystack.checkout-ttl-minutes:30}")
    private long checkoutTtlMinutes;

    @Transactional
    public OnlinePaymentInitResponseDTO start(OnlinePaymentInitRequestDTO request) {
        moduleGate.requireFees();
        ValidationUtils.requireNonNull(request, "Request body");
        BigDecimal amount = ValidationUtils.requireMoney(request.amount(), "Amount");
        Student student = getCurrentStudent.get();
        Term term = request.termId() == null ? getActiveTerm.get() : entityResolver.resolveTerm(request.termId());

        requireNoOpenCheckout(student, term);

        var position = feeBalances.forStudent(student, term).orElseThrow(() -> new BadRequestException(
                "You are not enrolled in the session of this term, so there is no fee to pay."));
        if (position.expected() == null) {
            throw new BadRequestException("The school has not set a fee for your class this term yet.");
        }
        if (position.balance().signum() == 0) {
            throw new BadRequestException("You have already paid your fees for this term in full.");
        }
        if (amount.compareTo(position.balance()) > 0) {
            throw new BadRequestException("The amount is more than your balance of " + position.balance().toPlainString());
        }
        int plan = recordFeePayment.checkPlan(student, term, position.expected(), position.balance(), amount,
                request.instalments());

        String email = student.getUser().getEmail();
        if (email == null || email.isBlank()) {
            throw new BadRequestException("Your account has no email address. Ask the school to add one.");
        }
        OnlineFeePayment attempt = new OnlineFeePayment();
        attempt.setReference("MER-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        attempt.setStudent(student);
        attempt.setTerm(term);
        attempt.setAmount(amount);
        attempt.setInstalments(plan);
        try {
            attempts.saveAndFlush(attempt);
        } catch (DataIntegrityViolationException e) {
            // the open_key constraint: another request opened a checkout for this student and term first
            throw new ConflictException("You already have a payment in progress. Finish it, or check its status, before starting another.");
        }

        var initialised = paystack.initialise(email, amount, attempt.getReference(), callbackUrl,
                Map.of("studentNo", String.valueOf(student.getStudentNo()), "termId", term.getId()));
        return new OnlinePaymentInitResponseDTO(initialised.authorizationUrl(), attempt.getReference());
    }

    /** Called for the signed-in student coming back from Paystack. */
    @Transactional
    public OnlinePaymentResultDTO verifyMine(String reference) {
        OnlineFeePayment attempt = attempts.lockByReference(reference)
                .orElseThrow(() -> new NotFoundException("Payment not found"));
        if (SecurityUtils.principal().isStudent()
                && !attempt.getStudent().getId().equals(getCurrentStudent.get().getId())) {
            throw new ForbiddenException("This payment belongs to another student");
        }
        return settleLocked(attempt);
    }

    /** Called from the webhook: no signed-in user, the signature was already checked. */
    @Transactional
    public void settleFromWebhook(String reference) {
        attempts.lockByReference(reference).ifPresentOrElse(this::settleLocked,
                () -> log.warn("Paystack webhook for an unknown reference {}", reference));
    }

    /** A new checkout for a payment that did not go through. Paystack never reuses a reference. */
    @Transactional
    public OnlinePaymentInitResponseDTO retry(String reference) {
        OnlinePaymentResultDTO old = verifyMine(reference); // also checks the attempt is the caller's
        OnlineFeePayment attempt = attempts.lockByReference(reference).orElseThrow();
        // Only retry when Paystack confirms no money moved, so a slow payment is never charged twice.
        if ("SUCCESS".equals(old.status()) || !java.util.Set.of("failed", "abandoned", "reversed")
                .contains(paystack.verify(reference).status().toLowerCase())) {
            throw new BadRequestException("This payment cannot be retried. Check its status or contact the school.");
        }
        return start(new OnlinePaymentInitRequestDTO(attempt.getTerm().getId(), attempt.getAmount(), attempt.getInstalments()));
    }

    /** The caller's latest attempt, if it has not succeeded. */
    @Transactional(readOnly = true)
    public OnlinePaymentResultDTO unfinished() {
        return attempts.findFirstByStudentIdOrderByIdDesc(getCurrentStudent.get().getId())
                .filter(a -> a.getStatus() != OnlineFeePayment.Status.SUCCESS)
                .map(a -> result(a, "Your last payment was not completed."))
                .orElse(null);
    }

    /**
     * Refuses a new checkout while an earlier one for the same student and term is open. The earlier one is
     * checked with Paystack first: it may have been paid, have failed, or have run out since.
     */
    private void requireNoOpenCheckout(Student student, Term term) {
        for (OnlineFeePayment open : attempts.lockByStudentAndTermAndStatus(student.getId(), term.getId(),
                OnlineFeePayment.Status.PENDING)) {
            settleLocked(open);
            if (open.getStatus() == OnlineFeePayment.Status.PENDING) {
                throw new ConflictException(openCheckoutMessage(open));
            }
        }
    }

    private String openCheckoutMessage(OnlineFeePayment open) {
        long minutes = Duration.between(LocalDateTime.now(), open.getCreatedAt().plusMinutes(checkoutTtlMinutes)).toMinutes() + 1;
        if (minutes > 0) {
            return "You already have a payment in progress (reference " + open.getReference() + "). Finish it on Paystack. "
                    + "If you closed that page, you can start a new payment in about " + minutes + " minute"
                    + (minutes == 1 ? "" : "s") + ".";
        }
        return "Your earlier payment (reference " + open.getReference() + ") is still being confirmed by Paystack. "
                + "Check its status, then try again once it has settled.";
    }

    /** "Abandoned" is only believed after the checkout window: until then the student may still pay it. */
    private boolean checkoutExpired(OnlineFeePayment attempt) {
        return attempt.getCreatedAt() == null
                || attempt.getCreatedAt().plusMinutes(checkoutTtlMinutes).isBefore(LocalDateTime.now());
    }

    private OnlinePaymentResultDTO settleLocked(OnlineFeePayment attempt) {
        if (attempt.getStatus() == OnlineFeePayment.Status.SUCCESS) {
            return result(attempt, "Payment received. Thank you.");
        }
        var verified = paystack.verify(attempt.getReference());
        if (verified.success()) {
            if (verified.amountNaira().compareTo(attempt.getAmount()) != 0 || !"NGN".equalsIgnoreCase(verified.currency())) {
                attempt.setStatus(OnlineFeePayment.Status.FAILED);
                attempts.save(attempt);
                log.error("Paystack amount mismatch for {}: expected {} got {} {}", attempt.getReference(),
                        attempt.getAmount(), verified.amountNaira(), verified.currency());
                return result(attempt, "The amount paid did not match. Please contact the school with reference "
                        + attempt.getReference() + ".");
            }
            // Settle one payment of this student at a time, so two that land together each see the other.
            students.lockById(attempt.getStudent().getId());
            boolean overpays = feeBalances.forStudent(attempt.getStudent(), attempt.getTerm())
                    .filter(position -> position.expected() != null)
                    .map(position -> attempt.getAmount().compareTo(position.balance()) > 0)
                    .orElse(false);
            var recorded = recordFeePayment.recordConfirmedOnline(attempt.getStudent(), attempt.getTerm(),
                    attempt.getAmount(), attempt.getReference(), attempt.getInstalments());
            attempt.setStatus(OnlineFeePayment.Status.SUCCESS);
            attempt.setSettledAt(LocalDateTime.now());
            attempts.save(attempt);
            if (overpays) {
                // The money is already taken, so it is recorded as it happened; the school has to refund the extra.
                log.error("Paystack payment {} of {} landed after the fee of student {} was already covered; refund needed",
                        attempt.getReference(), attempt.getAmount(), attempt.getStudent().getStudentNo());
                auditTrail.record("FEE_PAYMENT_OVERPAID", "FeePayment", recorded.getId(),
                        "Payment " + attempt.getReference() + " of " + attempt.getAmount() + " for "
                                + attempt.getStudent().getStudentNo() + " is more than was owed. Refund the extra.");
                return result(attempt, "Payment received, but it is more than you owed, so you may have been charged twice. "
                        + "Please contact the school with reference " + attempt.getReference() + " to have the extra refunded.");
            }
            return result(attempt, "Payment received. Thank you.");
        }
        boolean abandoned = "abandoned".equalsIgnoreCase(verified.status());
        if ("failed".equalsIgnoreCase(verified.status()) || "reversed".equalsIgnoreCase(verified.status())
                || (abandoned && checkoutExpired(attempt))) {
            attempt.setStatus(OnlineFeePayment.Status.FAILED);
            attempts.save(attempt);
            return result(attempt, "The payment did not go through. You have not been charged.");
        }
        if (abandoned) {
            return result(attempt, "This payment has not been completed yet. If you closed the Paystack page without paying, "
                    + "you can start a new payment in a few minutes.");
        }
        return result(attempt, "We have not received confirmation yet. If you were charged, it will show here shortly.");
    }

    private OnlinePaymentResultDTO result(OnlineFeePayment attempt, String message) {
        return new OnlinePaymentResultDTO(attempt.getStatus().name(), attempt.getReference(), attempt.getAmount(), message);
    }
}
