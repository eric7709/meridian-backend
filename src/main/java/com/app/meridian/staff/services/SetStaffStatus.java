package com.app.meridian.staff.services;

import com.app.meridian.auth.services.TokenIssuer;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.security.SecurityUtils;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffEvents;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.staff.utils.StaffMapper;
import com.app.meridian.user.UserRepository;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Activates or deactivates a staff member by their staff id. The login account is what actually
 * carries the status, so this flips it on the linked user without needing the user id (the generic
 * user-status endpoint only resolves administrators for a superadmin).
 */
@Service
@RequiredArgsConstructor
public class SetStaffStatus {

    private final StaffRepository staffRepository;
    private final UserRepository userRepository;
    private final TokenIssuer tokenIssuer;
    private final StaffEvents staffEvents;
    private final StaffMapper staffMapper;

    @Transactional
    public Staff set(Long staffId, boolean active) {
        ValidationUtils.requireNonNull(staffId, "Staff ID");
        Staff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new NotFoundException("Staff not found"));
        var user = staff.getUser();
        if (!active && user.getId().equals(SecurityUtils.userId())) {
            throw new BadRequestException("You cannot deactivate your own account");
        }
        user.setActive(active);
        userRepository.save(user);
        if (!active) {
            tokenIssuer.revokeAllForUser(user.getId());
        }
        staffEvents.broadcastUpdated(staffMapper.toResponse(staff));
        return staff;
    }
}
