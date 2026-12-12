package com.app.meridian.branch;

import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.user.enums.Role;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/meridian/branches")
@Transactional
@RequiredArgsConstructor
public class BranchController {
    private final BranchRepository branches;
    private final StaffRepository staff;

    public record BranchDTO(Long id, String name, String code, String phone, String email,
            String address, String city, String state, String country, Long principalId,
            String principalName, Boolean active) {}

    public record PrincipalDTO(Long id, String fullName, String email, Role role) {}

    @GetMapping("/principals")
    @PreAuthorize("hasRole('SUPERADMIN')")
    public List<PrincipalDTO> principals(@RequestParam(required = false) String search) {
        return staff.findPrincipalStaff(search == null || search.isBlank() ? "" : search.trim())
                .stream().map(p -> new PrincipalDTO(p.getId(), p.getFullName(), p.getEmail(), Role.PRINCIPAL)).toList();
    }

    @GetMapping("/switcher")
    @PreAuthorize("hasRole('SUPERADMIN')")
    public List<BranchRepository.BranchOption> switcherOptions() {
        return branches.findAllBranchOptions();
    }

    @GetMapping
    public List<BranchDTO> list() {
        long own = BranchContext.current();
        return branches.findAll().stream().filter(b -> own == 0 || b.getId() == own)
                .map(this::dto).toList();
    }

    /** All branches for the superadmin management link only. The selected branch is
     * accepted as request context but deliberately does not filter this list. */
    @GetMapping("/management")
    @PreAuthorize("hasRole('SUPERADMIN')")
    public List<BranchDTO> managementList(@RequestParam(required = false) Long branchId) {
        return branches.findAllForSuperadminManagement().stream().map(this::dto).toList();
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPERADMIN')")
    public BranchDTO create(@RequestBody BranchDTO request) {
        validate(request);
        Branch branch = new Branch();
        apply(branch, request);
        return dto(branches.save(branch));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SUPERADMIN')")
    public BranchDTO update(@PathVariable Long id, @RequestBody BranchDTO request) {
        Branch branch = branches.findById(id).orElseThrow(() -> new BadRequestException("Branch not found"));
        validate(request);
        apply(branch, request);
        return dto(branches.save(branch));
    }

    private void validate(BranchDTO request) {
        if (request.name() == null || request.name().isBlank()) throw new BadRequestException("Name is required");
        if (request.principalId() != null) {
            boolean principalExists = staff.findPrincipalStaff("").stream()
                    .anyMatch(principal -> principal.getId().equals(request.principalId()));
            if (!principalExists)
                throw new BadRequestException("Only an existing staff member with the Principal role can be assigned to a branch");
        }
    }

    private void apply(Branch branch, BranchDTO request) {
        branch.setName(request.name().trim());
        branch.setCode(trim(request.code())); branch.setPhone(trim(request.phone()));
        branch.setEmail(trim(request.email())); branch.setAddress(trim(request.address()));
        branch.setCity(trim(request.city())); branch.setState(trim(request.state()));
        branch.setCountry(trim(request.country()));
        branch.setPrincipal(request.principalId() == null ? null : staff.getReferenceById(request.principalId()));
        branch.setActive(request.active() == null || request.active());
    }
    private String trim(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private BranchDTO dto(Branch b) {
        Staff principal = b.getPrincipal();
        return new BranchDTO(b.getId(), b.getName(), b.getCode(), b.getPhone(), b.getEmail(),
                b.getAddress(), b.getCity(), b.getState(), b.getCountry(),
                principal == null ? null : principal.getId(),
                principal == null || principal.getUser() == null ? null : principal.getUser().getFullName(), b.getActive());
    }
}
