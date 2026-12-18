package com.app.meridian.branch;

import com.app.meridian.exceptions.BadRequestException;
import jakarta.persistence.PrePersist;

/** New users and classrooms take the caller's branch, never one from the request body. */
public class BranchStamp {
    public interface Owned {
        Long getBranchId();
        void setBranchId(Long id);
        default boolean branchRequired() { return true; }
        default boolean takesCallerBranch() { return branchRequired(); }
    }

    @PrePersist
    void stamp(Object entity) {
        Owned owned = (Owned) entity;
        long current = BranchContext.current();
        if (current != 0 && owned.takesCallerBranch()) owned.setBranchId(current);
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && owned.branchRequired() && owned.getBranchId() == null) {
            throw new BadRequestException("Select a branch first");
        }
    }
}
