package com.app.meridian.transfer.services;

import java.util.List;

import org.springframework.stereotype.Component;

import com.app.meridian.auth.services.TokenIssuer;
import com.app.meridian.branch.Branch;
import com.app.meridian.branch.BranchContext;
import com.app.meridian.branch.BranchRepository;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.user.User;
import com.app.meridian.user.UserRepository;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

/** The checks and the branch change that student and staff transfers share. */
@Component
@RequiredArgsConstructor
class TransferSupport {

    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;
    private final TokenIssuer tokenIssuer;

    Branch destination(Long branchId, List<Long> ids) {
        if (BranchContext.current() != 0) {
            throw new BadRequestException("Transfers must be made across all branches");
        }
        if (ids == null || ids.isEmpty()) {
            throw new BadRequestException("Select at least one person to transfer");
        }
        if (branchId == null) {
            throw new BadRequestException("Select the destination branch");
        }
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new NotFoundException("Branch not found"));
        if (Boolean.FALSE.equals(branch.getActive())) {
            throw new BadRequestException(branch.getName() + " is inactive");
        }
        return branch;
    }

    void move(User user, Branch to) {
        if (to.getId().equals(user.getBranchId())) {
            throw new ConflictException(user.getFullName() + " is already in " + to.getName());
        }
        // users.branch_id is not updatable through the entity on purpose, so write it directly.
        userRepository.moveToBranch(user.getId(), to.getId());
        entityManager.refresh(user);
        // The old branch is written into the session token; make them sign in again.
        tokenIssuer.revokeAllForUser(user.getId());
    }
}
