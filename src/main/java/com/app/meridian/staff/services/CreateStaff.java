package com.app.meridian.staff.services;

import java.time.Year;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.app.meridian.branch.Branch;
import com.app.meridian.branch.BranchRepository;
import com.app.meridian.department.Department;
import com.app.meridian.exceptions.ConflictException;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffEvents;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.staff.dto.StaffRequestDTO;
import com.app.meridian.staff.enums.EmploymentType;
import com.app.meridian.staff.utils.StaffMapper;
import com.app.meridian.user.User;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CreateStaff {

    private final EntityResolver entityResolver;
    private final StaffRepository staffRepository;
    private final StaffEvents staffEvents;
    private final StaffMapper staffMapper;
    private final BranchRepository branchRepository;

    @Transactional
    public Staff create(StaffRequestDTO request) {
        ValidationUtils.requireNonNull(request, "Request body");
        ValidationUtils.requireNonNull(request.staffRole(), "staffRole");
        ValidationUtils.requireNonNull(request.userId(), "user");

        User user = entityResolver.resolveUser(request.userId());
        Department department = entityResolver.resolveDepartment(request.departmentId());

        if (request.staffNo() != null && staffRepository.existsByStaffNoIgnoreCase(request.staffNo().trim())) {
            throw new ConflictException("Staff with this staffNo already exists");
        }

        Staff entity = new Staff();
        String staffNo = request.staffNo() == null || request.staffNo().isBlank()
                ? nextStaffNo(user.getBranchId())
                : request.staffNo().trim();
        entity.setStaffNo(staffNo);
        entity.setStaffRole(request.staffRole());
        entity.setEmploymentType(request.employmentType() == null ? EmploymentType.FULL_TIME : request.employmentType());
        entity.setPhone(ValidationUtils.trimOrNull(request.phone()));
        entity.setNationality(ValidationUtils.trimOrNull(request.nationality()));
        entity.setStateOfOrigin(ValidationUtils.trimOrNull(request.stateOfOrigin()));
        entity.setLgaOfOrigin(ValidationUtils.trimOrNull(request.lgaOfOrigin()));
        entity.setReligion(ValidationUtils.trimOrNull(request.religion()));
        entity.setHomeAddress(ValidationUtils.trimOrNull(request.homeAddress()));
        entity.setPlaceOfBirth(ValidationUtils.trimOrNull(request.placeOfBirth()));
        entity.setHometown(ValidationUtils.trimOrNull(request.hometown()));
        entity.setResidentialState(ValidationUtils.trimOrNull(request.residentialState()));
        entity.setResidentialLga(ValidationUtils.trimOrNull(request.residentialLga()));
        entity.setResidentialCity(ValidationUtils.trimOrNull(request.residentialCity()));
        entity.setUser(user);
        entity.setDepartment(department);

        Staff saved = staffRepository.save(entity);
        staffEvents.broadcastCreated(staffMapper.toResponse(saved));
        return saved;
    }

    public String nextStaffNo(Long branchId) {
        if (branchId == null) {
            throw new com.app.meridian.exceptions.BadRequestException("A branch must be selected before generating a staff number");
        }

        // Lock the branch row so two registrations in the same branch cannot
        // allocate the same serial number concurrently.
        Branch branch = branchRepository.findByIdForUpdate(branchId)
                .orElseThrow(() -> new com.app.meridian.exceptions.BadRequestException("Branch not found"));
        String branchCode = branch.getCode();
        if (branchCode == null || branchCode.isBlank()) {
            throw new com.app.meridian.exceptions.BadRequestException(
                    "Set a branch code for " + branch.getName() + " before registering staff");
        }
        branchCode = branchCode.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (branchCode.isBlank()) {
            throw new com.app.meridian.exceptions.BadRequestException("The branch code must contain letters or numbers");
        }

        return nextStaffNoForCode(branchCode);
    }

    /** Super administrators belong to no branch, so their numbers use the "MAIN" code. */
    public String nextSuperAdminStaffNo() {
        return nextStaffNoForCode("MAIN");
    }

    private String nextStaffNoForCode(String branchCode) {
        String prefix = "STF" + Year.now().getValue() + branchCode;
        int highest = 0;
        Pattern suffixPattern = Pattern.compile("^" + Pattern.quote(prefix) + "(\\d+)$", Pattern.CASE_INSENSITIVE);
        for (String existing : staffRepository.findStaffNumbersByPrefixGlobally(prefix)) {
            if (existing == null) continue;
            Matcher matcher = suffixPattern.matcher(existing.trim());
            if (matcher.matches()) {
                try { highest = Math.max(highest, Integer.parseInt(matcher.group(1))); }
                catch (NumberFormatException ignored) { /* Ignore malformed legacy values. */ }
            }
        }
        return prefix + String.format(Locale.ROOT, "%04d", highest + 1);
    }
}
