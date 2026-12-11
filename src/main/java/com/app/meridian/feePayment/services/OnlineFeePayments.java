package com.app.meridian.feePayment.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.exceptions.BadRequestException;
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

    @Value("${meridian.paystack.callback-url:http://localhost:3000/student/fees/callback}")
    private String callbackUrl;

    @Transactional
    public OnlinePaymentInitResponseDTO start(OnlinePaymentInitRequestDTO request) {
        moduleGate.requireFees();
        ValidationUtils.requireNonNull(request, "Request body");
        BigDecimal amount = ValidationUtils.requireMoney(request.amount(), "Amount");
        Student student = getCurrentStudent.get();
        Term term = request.termId() == null ? getActiveTerm.get() : entityResolver.resolveTerm(request.termId());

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
        attempts.save(attempt);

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
            recordFeePayment.recordConfirmedOnline(attempt.getStudent(), attempt.getTerm(), attempt.getAmount(),
                    attempt.getReference(), attempt.getInstalments());
            attempt.setStatus(OnlineFeePayment.Status.SUCCESS);
            attempt.setSettledAt(LocalDateTime.now());
            attempts.save(attempt);
            return result(attempt, "Payment received. Thank you.");
        }
        if ("failed".equalsIgnoreCase(verified.status()) || "abandoned".equalsIgnoreCase(verified.status())
                || "reversed".equalsIgnoreCase(verified.status())) {
            attempt.setStatus(OnlineFeePayment.Status.FAILED);
            attempts.save(attempt);
            return result(attempt, "The payment did not go through. You have not been charged.");
        }
        return result(attempt, "We have not received confirmation yet. If you were charged, it will show here shortly.");
    }

    private OnlinePaymentResultDTO result(OnlineFeePayment attempt, String message) {
        return new OnlinePaymentResultDTO(attempt.getStatus().name(), attempt.getReference(), attempt.getAmount(), message);
    }
}
