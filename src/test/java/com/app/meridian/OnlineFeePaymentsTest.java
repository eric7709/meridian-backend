package com.app.meridian;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.app.meridian.auditLog.services.AuditTrail;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.feePayment.FeePayment;
import com.app.meridian.feePayment.OnlineFeePayment;
import com.app.meridian.feePayment.OnlineFeePaymentRepository;
import com.app.meridian.feePayment.dto.FeeBalanceDTO;
import com.app.meridian.feePayment.dto.OnlinePaymentInitRequestDTO;
import com.app.meridian.feePayment.dto.OnlinePaymentResultDTO;
import com.app.meridian.feePayment.online.PaystackClient;
import com.app.meridian.feePayment.services.FeeBalances;
import com.app.meridian.feePayment.services.OnlineFeePayments;
import com.app.meridian.feePayment.services.RecordFeePayment;
import com.app.meridian.schoolSettings.services.ModuleGate;
import com.app.meridian.security.UserPrincipal;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.student.services.GetCurrentStudent;
import com.app.meridian.term.Term;
import com.app.meridian.term.services.GetActiveTerm;
import com.app.meridian.user.enums.Role;
import com.app.meridian.utils.EntityResolver;

/**
 * A student must never be charged twice for the same fee: one open checkout per term, "abandoned" is not
 * treated as dead while it can still be paid, and a duplicate that still lands is recorded and flagged.
 * Plain unit test: Paystack and the database are mocked.
 */
class OnlineFeePaymentsTest {

    private final ModuleGate moduleGate = mock(ModuleGate.class);
    private final EntityResolver entityResolver = mock(EntityResolver.class);
    private final GetCurrentStudent getCurrentStudent = mock(GetCurrentStudent.class);
    private final GetActiveTerm getActiveTerm = mock(GetActiveTerm.class);
    private final FeeBalances feeBalances = mock(FeeBalances.class);
    private final RecordFeePayment recordFeePayment = mock(RecordFeePayment.class);
    private final OnlineFeePaymentRepository attempts = mock(OnlineFeePaymentRepository.class);
    private final PaystackClient paystack = mock(PaystackClient.class);
    private final StudentRepository students = mock(StudentRepository.class);
    private final AuditTrail auditTrail = mock(AuditTrail.class);

    private OnlineFeePayments service;
    private Student student;
    private Term term;

    @BeforeEach
    void setUp() {
        service = new OnlineFeePayments(moduleGate, entityResolver, getCurrentStudent, getActiveTerm, feeBalances,
                recordFeePayment, attempts, paystack, students, auditTrail);
        ReflectionTestUtils.setField(service, "checkoutTtlMinutes", 30L);
        student = new Student();
        student.setId(7L);
        student.setStudentNo("2026000001");
        term = new Term();
        term.setId(3L);
        when(getCurrentStudent.get()).thenReturn(student);
        when(getActiveTerm.get()).thenReturn(term);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new UserPrincipal(100L, "student1", "Student One", Role.STUDENT, 1L), null,
                List.of(new SimpleGrantedAuthority("ROLE_STUDENT"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aSecondCheckoutIsRefusedWhileOneIsOpen() {
        OnlineFeePayment open = attempt("MER-OPEN", 2);
        when(attempts.lockByStudentAndTermAndStatus(7L, 3L, OnlineFeePayment.Status.PENDING)).thenReturn(List.of(open));
        when(paystack.verify("MER-OPEN")).thenReturn(new PaystackClient.Verified(false, "abandoned", BigDecimal.ZERO, "NGN"));

        assertThatThrownBy(() -> service.start(new OnlinePaymentInitRequestDTO(null, new BigDecimal("1000.00"), 1)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("MER-OPEN");

        verify(paystack, never()).initialise(any(), any(), any(), any(), any());
        assertThat(open.getStatus()).isEqualTo(OnlineFeePayment.Status.PENDING);
    }

    @Test
    void anAbandonedCheckoutInsideItsWindowStaysOpen() {
        OnlineFeePayment open = attempt("MER-NEW", 5);
        when(attempts.lockByReference("MER-NEW")).thenReturn(Optional.of(open));
        when(paystack.verify("MER-NEW")).thenReturn(new PaystackClient.Verified(false, "abandoned", BigDecimal.ZERO, "NGN"));

        OnlinePaymentResultDTO result = service.verifyMine("MER-NEW");

        assertThat(result.status()).isEqualTo("PENDING");
        assertThat(open.getStatus()).isEqualTo(OnlineFeePayment.Status.PENDING);
        assertThat(open.getOpenKey()).isEqualTo("7:3");
    }

    @Test
    void anAbandonedCheckoutPastItsWindowIsClosedAndFreesTheSlot() {
        OnlineFeePayment old = attempt("MER-OLD", 45);
        when(attempts.lockByReference("MER-OLD")).thenReturn(Optional.of(old));
        when(paystack.verify("MER-OLD")).thenReturn(new PaystackClient.Verified(false, "abandoned", BigDecimal.ZERO, "NGN"));

        OnlinePaymentResultDTO result = service.verifyMine("MER-OLD");

        assertThat(result.status()).isEqualTo("FAILED");
        assertThat(old.getOpenKey()).isNull();
    }

    @Test
    void aDuplicatePaymentIsRecordedAndFlaggedForRefund() {
        OnlineFeePayment late = attempt("MER-LATE", 60);
        when(attempts.lockByReference("MER-LATE")).thenReturn(Optional.of(late));
        when(paystack.verify("MER-LATE")).thenReturn(new PaystackClient.Verified(true, "success", new BigDecimal("1000.00"), "NGN"));
        // an earlier payment already cleared the whole fee
        when(feeBalances.forStudent(student, term)).thenReturn(Optional.of(position(BigDecimal.ZERO)));
        FeePayment recorded = new FeePayment();
        recorded.setId(55L);
        when(recordFeePayment.recordConfirmedOnline(student, term, late.getAmount(), "MER-LATE", 1)).thenReturn(recorded);

        OnlinePaymentResultDTO result = service.verifyMine("MER-LATE");

        assertThat(result.status()).isEqualTo("SUCCESS");
        assertThat(result.message()).contains("charged twice").contains("MER-LATE");
        verify(students).lockById(7L);
        verify(auditTrail).record(eq("FEE_PAYMENT_OVERPAID"), eq("FeePayment"), eq(55L), anyString());
    }

    @Test
    void aNormalPaymentIsNotFlagged() {
        OnlineFeePayment pending = attempt("MER-OK", 10);
        when(attempts.lockByReference("MER-OK")).thenReturn(Optional.of(pending));
        when(paystack.verify("MER-OK")).thenReturn(new PaystackClient.Verified(true, "success", new BigDecimal("1000.00"), "NGN"));
        when(feeBalances.forStudent(student, term)).thenReturn(Optional.of(position(new BigDecimal("1000.00"))));
        when(recordFeePayment.recordConfirmedOnline(student, term, pending.getAmount(), "MER-OK", 1)).thenReturn(new FeePayment());

        OnlinePaymentResultDTO result = service.verifyMine("MER-OK");

        assertThat(result.message()).isEqualTo("Payment received. Thank you.");
        assertThat(pending.getOpenKey()).isNull();
        verify(auditTrail, never()).record(any(), any(), any(), any());
    }

    @Test
    void theOpenKeyFollowsTheStatus() {
        OnlineFeePayment open = attempt("MER-KEY", 0);
        assertThat(open.getOpenKey()).isEqualTo("7:3");

        open.setStatus(OnlineFeePayment.Status.SUCCESS);

        assertThat(open.getOpenKey()).isNull();
    }

    private OnlineFeePayment attempt(String reference, long minutesOld) {
        OnlineFeePayment attempt = new OnlineFeePayment();
        attempt.setReference(reference);
        attempt.setStudent(student);
        attempt.setTerm(term);
        attempt.setAmount(new BigDecimal("1000.00"));
        attempt.setInstalments(1);
        attempt.setCreatedAt(LocalDateTime.now().minusMinutes(minutesOld));
        return attempt;
    }

    /** A fee of 1000.00 with this much still owed. */
    private FeeBalanceDTO position(BigDecimal balance) {
        BigDecimal expected = new BigDecimal("1000.00");
        return new FeeBalanceDTO(7L, "Student One", "2026000001", 1L, "JSS 1A", "JSS1", 3L,
                expected, expected.subtract(balance), balance,
                balance.signum() == 0 ? "PAID" : "UNPAID", 1, balance.signum() == 0 ? 1 : 0);
    }
}
