package com.app.meridian.staff.services;

import com.app.meridian.auth.services.TokenIssuer;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.security.SecurityUtils;
import com.app.meridian.staff.StaffEvents;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.user.UserRepository;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Removes a staff member together with their login. Leaving the login behind would let a deleted
 * person still sign in, so both go. A staff member who is still referenced by other records
 * (classes, assignments, a branch principal slot...) is refused with a message that points at
 * deactivating instead.
 */
@Service
@RequiredArgsConstructor
public class DeleteStaff {

    private final StaffRepository staffRepository;
    private final UserRepository userRepository;
    private final TokenIssuer tokenIssuer;
    private final StaffEvents staffEvents;

    @Transactional
    public void delete(Long id) {
        ValidationUtils.requireNonNull(id, "Staff ID");
        var staff = staffRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Staff not found"));
        var user = staff.getUser();
        if (user != null && user.getId().equals(SecurityUtils.userId())) {
            throw new BadRequestException("You cannot delete your own account");
        }
        try {
            staffRepository.delete(staff);
            staffRepository.flush();
            if (user != null) {
                userRepository.delete(user);
                userRepository.flush();
            }
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException(
                    "This staff member is linked to existing records (classes, assignments or a branch). Deactivate them instead.");
        }
        if (user != null) {
            tokenIssuer.revokeAllForUser(user.getId());
        }
        staffEvents.broadcastDeleted(id);
    }
}
