package com.app.meridian.feePayment.services;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.feePayment.FeePayment;
import com.app.meridian.feePayment.FeePaymentRepository;
import com.app.meridian.feePayment.FeePlanRepository;
import com.app.meridian.feePayment.dto.FeeBalanceDTO;
import com.app.meridian.feePayment.dto.FeePaymentResponseDTO;
import com.app.meridian.feePayment.utils.FeePaymentMapper;

import lombok.RequiredArgsConstructor;

/**
 * Adds the part-payment story to each payment: which payment it was (1st, 2nd, 3rd), the plan the
 * student chose, the fee, and what was still owed afterwards. Works per student and term, so a page
 * of payments costs a few small queries, not one per row of the whole table.
 */
@Component
@RequiredArgsConstructor
public class FeePaymentDetails {

    private final FeePaymentMapper mapper;
    private final FeePaymentRepository feePaymentRepository;
    private final FeePlanRepository feePlanRepository;
    private final FeeBalances feeBalances;

    @Transactional(readOnly = true)
    public List<FeePaymentResponseDTO> enrich(List<FeePayment> payments) {
        Map<String, List<FeePayment>> history = new HashMap<>();
        Map<String, FeeBalanceDTO> positions = new HashMap<>();
        List<FeePaymentResponseDTO> out = new ArrayList<>();
        for (FeePayment payment : payments) {
            Long studentId = payment.getStudent().getId();
            Long termId = payment.getTerm().getId();
            String key = studentId + ":" + termId;
            List<FeePayment> all = history.computeIfAbsent(key, k -> {
                List<FeePayment> rows = new ArrayList<>(feePaymentRepository.findByStudentIdAndTermId(studentId, termId));
                rows.sort(Comparator.comparing(FeePayment::getPaidOn).thenComparing(FeePayment::getId));
                return rows;
            });
            FeeBalanceDTO position = positions.computeIfAbsent(key,
                    k -> feeBalances.forStudent(payment.getStudent(), payment.getTerm()).orElse(null));

            FeePaymentResponseDTO dto = mapper.toResponse(payment);
            BigDecimal running = BigDecimal.ZERO;
            int number = 0;
            for (FeePayment p : all) {
                running = running.add(p.getAmount());
                number++;
                if (p.getId().equals(payment.getId())) {
                    break;
                }
            }
            dto.setInstalmentNo(number);
            dto.setPlan(feePlanRepository.findByStudentIdAndTermId(studentId, termId)
                    .map(plan -> plan.getInstalments()).orElse(null));
            if (position != null && position.expected() != null) {
                dto.setFee(position.expected());
                dto.setBalanceAfter(position.expected().subtract(running).max(BigDecimal.ZERO));
            }
            out.add(dto);
        }
        return out;
    }
}
