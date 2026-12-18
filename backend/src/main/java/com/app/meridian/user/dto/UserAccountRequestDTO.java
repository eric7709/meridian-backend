package com.app.meridian.user.dto;

import com.app.meridian.user.enums.Role;

/** Account creation/update payload. Branch is optional for global accounts. */
public record UserAccountRequestDTO(
        String identifier,
        String email,
        String password,
        String fullName,
        Role role,
        Boolean active,
        Long branchId) {

    /** Backwards-compatible constructor used by staff registration. */
    public UserAccountRequestDTO(String identifier, String email, String password, String fullName, Role role, Boolean active) {
        this(identifier, email, password, fullName, role, active, null);
    }
}
