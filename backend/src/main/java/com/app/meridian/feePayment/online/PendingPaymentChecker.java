package com.app.meridian.feePayment.online;

import com.app.meridian.feePayment.OnlineFeePayment;
import com.app.meridian.feePayment.OnlineFeePaymentRepository;
import com.app.meridian.feePayment.services.OnlineFeePayments;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Safety net for a lost webhook or a network error: asks Paystack again about pending payments. */
@Slf4j
@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class PendingPaymentChecker {

    private final OnlineFeePaymentRepository attempts;
    private final OnlineFeePayments payments;
    private final PaystackClient paystack;

    @Scheduled(initialDelay = 60_000, fixedDelay = 600_000)
    public void check() {
        if (!paystack.configured()) return;
        LocalDateTime now = LocalDateTime.now();
        for (var attempt : attempts.findTop50ByStatusAndCreatedAtBetweenOrderByCreatedAtDesc(
                OnlineFeePayment.Status.PENDING, now.minusDays(2), now.minusMinutes(15))) {
            try {
                payments.settleFromWebhook(attempt.getReference());
            } catch (Exception e) {
                log.warn("Could not check payment {}; will try again", attempt.getReference(), e);
            }
        }
    }
}
