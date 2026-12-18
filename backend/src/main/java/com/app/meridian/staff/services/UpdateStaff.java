package com.app.meridian.staff.services;

import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffEvents;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.staff.dto.StaffRequestDTO;
import com.app.meridian.staff.utils.StaffMapper;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Applies only the fields present in the request; everything else is left alone. */
@Service
@RequiredArgsConstructor
public class UpdateStaff {

    private final EntityResolver entityResolver;
    private final StaffRepository staffRepository;
    private final StaffEvents staffEvents;
    private final StaffMapper staffMapper;

    @Transactional
    public Staff update(Long id, StaffRequestDTO request) {
        ValidationUtils.requireNonNull(id, "Staff ID");
        ValidationUtils.requireNonNull(request, "Request body");
        Staff entity = staffRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Staff not found"));
        if (request.userId() != null) {
            entity.setUser(entityResolver.resolveUser(request.userId()));
        }
        if (request.departmentId() != null) {
            entity.setDepartment(entityResolver.resolveDepartment(request.departmentId()));
        }

        if (request.staffNo() != null && !request.staffNo().isBlank()) {
            if (staffRepository.existsByStaffNoIgnoreCaseAndIdNot(request.staffNo().trim(), id)) {
                throw new ConflictException("Staff with this staffNo already exists");
            }
            entity.setStaffNo(request.staffNo().trim());
        }
        if (request.staffRole() != null) {
            entity.setStaffRole(request.staffRole());
        }
        if (request.employmentType() != null) {
            entity.setEmploymentType(request.employmentType());
        }
        if (request.phone() != null && !request.phone().isBlank()) {
            entity.setPhone(request.phone().trim());
        }
        ValidationUtils.requireNonBlankIfPresent(request.nationality(), "Nationality");
        ValidationUtils.requireNonBlankIfPresent(request.stateOfOrigin(), "State of origin");
        ValidationUtils.requireNonBlankIfPresent(request.lgaOfOrigin(), "Local government area of origin");
        ValidationUtils.requireNonBlankIfPresent(request.hometown(), "Hometown (town or village of origin)");
        ValidationUtils.requireNonBlankIfPresent(request.placeOfBirth(), "Place of birth");
        ValidationUtils.requireNonBlankIfPresent(request.religion(), "Religion");
        ValidationUtils.requireNonBlankIfPresent(request.homeAddress(), "Residential address");
        ValidationUtils.requireNonBlankIfPresent(request.residentialCity(), "City / town of residence");
        ValidationUtils.requireNonBlankIfPresent(request.residentialLga(), "Local government area of residence");
        ValidationUtils.requireNonBlankIfPresent(request.residentialState(), "State of residence");
        if (request.nationality() != null) entity.setNationality(ValidationUtils.trimOrNull(request.nationality()));
        if (request.stateOfOrigin() != null) entity.setStateOfOrigin(ValidationUtils.trimOrNull(request.stateOfOrigin()));
        if (request.lgaOfOrigin() != null) entity.setLgaOfOrigin(ValidationUtils.trimOrNull(request.lgaOfOrigin()));
        if (request.religion() != null) entity.setReligion(ValidationUtils.trimOrNull(request.religion()));
        if (request.homeAddress() != null) entity.setHomeAddress(ValidationUtils.trimOrNull(request.homeAddress()));
        if (request.placeOfBirth() != null) entity.setPlaceOfBirth(ValidationUtils.trimOrNull(request.placeOfBirth()));
        if (request.hometown() != null) entity.setHometown(ValidationUtils.trimOrNull(request.hometown()));
        if (request.residentialState() != null) entity.setResidentialState(ValidationUtils.trimOrNull(request.residentialState()));
        if (request.residentialLga() != null) entity.setResidentialLga(ValidationUtils.trimOrNull(request.residentialLga()));
        if (request.residentialCity() != null) entity.setResidentialCity(ValidationUtils.trimOrNull(request.residentialCity()));

        Staff saved = staffRepository.save(entity);
        staffEvents.broadcastUpdated(staffMapper.toResponse(saved));
        return saved;
    }
}
