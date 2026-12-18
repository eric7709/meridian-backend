package com.app.meridian.feePayment;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.app.meridian.feePayment.dto.FeePaymentRequestDTO;
import com.app.meridian.feePayment.dto.FeePaymentResponseDTO;
import com.app.meridian.feePayment.dto.FeeBalanceDTO;
import com.app.meridian.feePayment.dto.FeeStructureRequestDTO;
import com.app.meridian.feePayment.dto.FeeStructureResponseDTO;
import com.app.meridian.feePayment.dto.FeeSummaryDTO;
import com.app.meridian.feePayment.services.GetStudentFeeBalance;
import com.app.meridian.feePayment.services.SaveFeeStructure;
import com.app.meridian.feePayment.services.SearchFeeBalances;
import com.app.meridian.feePayment.services.GetFeeSummary;
import com.app.meridian.feePayment.services.GetStudentFees;
import com.app.meridian.feePayment.services.RecordFeePayment;
import com.app.meridian.common.PageResponse;
import com.app.meridian.feePayment.dto.FeePaymentSearchCriteria;
import com.app.meridian.feePayment.services.SearchFeePayments;
import com.app.meridian.feePayment.utils.FeePaymentMapper;
import com.app.meridian.schoolSettings.services.ModuleGate;
import org.springframework.data.domain.Page;

import lombok.RequiredArgsConstructor;

/** Optional module: every endpoint answers 404 while fees are switched off in settings. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/fees")
public class FeeController {

    private final RecordFeePayment recordFeePayment;
    private final GetFeeSummary getFeeSummary;
    private final GetStudentFees getStudentFees;
    private final SearchFeePayments searchFeePayments;
    private final ModuleGate moduleGate;
    private final SearchFeeBalances searchFeeBalances;
    private final GetStudentFeeBalance getStudentFeeBalance;
    private final SaveFeeStructure saveFeeStructure;
    private final FeeStructureRepository feeStructureRepository;
    private final com.app.meridian.feePayment.services.OnlineFeePayments onlineFeePayments;
    private final FeePaymentMapper feePaymentMapper;
    private final com.app.meridian.feePayment.services.FeePaymentDetails feePaymentDetails;

    /** Paged payment history, filterable by student, term, amount range and reference. */
    @GetMapping("/payments")
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT')")
    public PageResponse<FeePaymentResponseDTO> search(FeePaymentSearchCriteria criteria) {
        moduleGate.requireFees();
        Page<FeePayment> page = searchFeePayments.search(criteria);
        return new PageResponse<>(feePaymentDetails.enrich(page.getContent()), page.getNumber() + 1,
                page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT')")
    public FeeSummaryDTO summary(FeePaymentSearchCriteria criteria) {
        return getFeeSummary.summary(criteria);
    }

    /** Who owes what for a term: expected, paid, balance and status per student. */
    @GetMapping("/balances")
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT')")
    public PageResponse<FeeBalanceDTO> balances(@RequestParam Long termId,
            @RequestParam(required = false) Long classId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false, name = "q") String search,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int limit) {
        return searchFeeBalances.search(termId, classId, status, search, page, limit);
    }

    /** One student's position for a term (active term when omitted); a student only gets their own. */
    @GetMapping("/students/{studentId}/balance")
    @PreAuthorize("hasAnyRole('STUDENT','ADMIN','IT_SUPPORT')")
    public FeeBalanceDTO balance(@PathVariable Long studentId, @RequestParam(required = false) Long termId) {
        return getStudentFeeBalance.get(studentId, termId);
    }

    /** A student starts paying online: returns the Paystack page to send them to. */
    @PostMapping("/online/initialize")
    @PreAuthorize("hasRole('STUDENT')")
    public com.app.meridian.feePayment.dto.OnlinePaymentInitResponseDTO startOnline(
            @RequestBody com.app.meridian.feePayment.dto.OnlinePaymentInitRequestDTO request) {
        return onlineFeePayments.start(request);
    }

    @PostMapping("/online/retry/{reference}")
    @PreAuthorize("hasRole('STUDENT')")
    public com.app.meridian.feePayment.dto.OnlinePaymentInitResponseDTO retryOnline(@PathVariable String reference) {
        return onlineFeePayments.retry(reference);
    }

    @GetMapping("/online/unfinished")
    @PreAuthorize("hasRole('STUDENT')")
    public com.app.meridian.feePayment.dto.OnlinePaymentResultDTO unfinishedOnline() {
        return onlineFeePayments.unfinished();
    }

    /** The student comes back from Paystack: confirm what happened and record the payment. */
    @GetMapping("/online/verify/{reference}")
    @PreAuthorize("hasAnyRole('STUDENT','ADMIN','IT_SUPPORT')")
    public com.app.meridian.feePayment.dto.OnlinePaymentResultDTO verifyOnline(@PathVariable String reference) {
        return onlineFeePayments.verifyMine(reference);
    }

    @GetMapping("/structures")
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT')")
    public List<FeeStructureResponseDTO> structures(@RequestParam Long termId) {
        moduleGate.requireFees();
        return feeStructureRepository.findByTermId(termId).stream().map(this::toResponse).toList();
    }

    @PutMapping("/structures")
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT')")
    public List<FeeStructureResponseDTO> saveStructures(@RequestBody FeeStructureRequestDTO request) {
        return saveFeeStructure.save(request).stream().map(this::toResponse).toList();
    }

    private FeeStructureResponseDTO toResponse(FeeStructure fee) {
        return new FeeStructureResponseDTO(fee.getId(), fee.getTerm().getId(), fee.getLevel().name(), fee.getAmount());
    }

    @GetMapping("/students/{studentId}")
    @PreAuthorize("hasAnyRole('STUDENT','ADMIN','IT_SUPPORT')")
    public List<FeePaymentResponseDTO> forStudent(@PathVariable Long studentId) {
        return feePaymentDetails.enrich(getStudentFees.forStudent(studentId));
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT')")
    public FeePaymentResponseDTO record(@RequestBody FeePaymentRequestDTO request) {
        return feePaymentDetails.enrich(List.of(recordFeePayment.record(request))).get(0);
    }
}
