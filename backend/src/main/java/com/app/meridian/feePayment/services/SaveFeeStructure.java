package com.app.meridian.feePayment.services;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.auditLog.services.AuditTrail;
import com.app.meridian.classroom.enums.Level;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.feePayment.FeeStructure;
import com.app.meridian.feePayment.FeeStructureRepository;
import com.app.meridian.feePayment.dto.FeeStructureItemDTO;
import com.app.meridian.feePayment.dto.FeeStructureRequestDTO;
import com.app.meridian.schoolSettings.services.ModuleGate;
import com.app.meridian.term.Term;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** Saves the fee schedule of one term: one amount per class level. Empty / zero removes a level's fee. */
@Service
@RequiredArgsConstructor
public class SaveFeeStructure {

    private final ModuleGate moduleGate;
    private final EntityResolver entityResolver;
    private final FeeStructureRepository feeStructureRepository;
    private final AuditTrail auditTrail;

    @Transactional
    public List<FeeStructure> save(FeeStructureRequestDTO request) {
        moduleGate.requireFees();
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonNull(request.termId(), "Term");
        ValidationUtils.requireNotEmpty(request.items(), "Fee items");
        Term term = entityResolver.resolveTerm(request.termId());

        Set<Level> seen = new HashSet<>();
        for (FeeStructureItemDTO item : request.items()) {
            ValidationUtils.requireNonNull(item.level(), "Class level");
            if (!seen.add(item.level())) {
                throw new BadRequestException("Class level " + item.level() + " appears twice");
            }
            boolean remove = item.amount() == null || item.amount().signum() == 0;
            var existing = feeStructureRepository.findByTermIdAndLevelAndBranchId(term.getId(), item.level(), branch());
            if (remove) {
                existing.ifPresent(feeStructureRepository::delete);
                continue;
            }
            var amount = ValidationUtils.requireMoney(item.amount(), "Fee for " + item.level());
            FeeStructure fee = existing.orElseGet(FeeStructure::new);
            fee.setTerm(term);
            fee.setLevel(item.level());
            fee.setAmount(amount);
            feeStructureRepository.save(fee);
        }
        auditTrail.record("FEE_STRUCTURE_SAVED", "Term", term.getId(),
                "Fee schedule updated for " + term.getName() + " " + term.getSession().getLabel());
        return feeStructureRepository.findByTermId(term.getId());
    }

    private static Long branch() {
        long id = com.app.meridian.branch.BranchContext.current();
        if (id <= 0) throw new com.app.meridian.exceptions.BadRequestException("Select a branch before setting fees");
        return id;
    }
}
