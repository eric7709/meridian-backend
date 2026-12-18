package com.app.meridian.staff.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.media.ImageUrlPolicy;
import com.app.meridian.media.services.SetUserImage;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/** Sets or removes a staff member's photo from a link the frontend already uploaded. */
@Service
@RequiredArgsConstructor
public class SetStaffImage {

    private final StaffRepository staffRepository;
    private final SetUserImage setUserImage;
    private final ImageUrlPolicy imageUrlPolicy;

    @Transactional
    public Staff set(Long staffId, String imageUrl) {
        ValidationUtils.requireNonNull(staffId, "Staff ID");
        Staff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new NotFoundException("Staff not found"));
        setUserImage.apply(staff.getUser().getId(), imageUrlPolicy.clean(imageUrl));
        return staff;
    }
}
