package com.app.meridian.branch;

import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.user.enums.Role;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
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
    private final JdbcTemplate jdbc;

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

    /**
     * Deletes a branch that holds nothing. A branch that still owns people or records is refused with
     * a message saying what is left, because deleting it would orphan (or cascade-delete) that data;
     * deactivating it is the way to retire a branch that has history.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SUPERADMIN')")
    public void delete(@PathVariable Long id) {
        Branch branch = branches.findById(id).orElseThrow(() -> new NotFoundException("Branch not found"));
        if ("MAIN".equalsIgnoreCase(branch.getCode()) || "Main".equalsIgnoreCase(branch.getName())) {
            throw new BadRequestException("The default Main branch can't be deleted");
        }
        if (branches.count() <= 1) {
            throw new BadRequestException("You can't delete the only branch");
        }

        // Native counts on purpose: the Hibernate branch filter must not hide rows from this check.
        List<String> blockers = new ArrayList<>();
        addBlocker(blockers, "user", "select count(*) from users where branch_id = ?", id);
        addBlocker(blockers, "class", "select count(*) from classrooms where branch_id = ?", id);
        addBlocker(blockers, "fee structure", "select count(*) from fee_structures where branch_id = ?", id);
        addBlocker(blockers, "prefect assignment", "select count(*) from prefect_assignments where branch_id = ?", id);
        addBlocker(blockers, "announcement", "select count(*) from announcements where branch_id = ?", id);
        if (!blockers.isEmpty()) {
            throw new BadRequestException("\"" + branch.getName() + "\" still has " + String.join(", ", blockers)
                    + ". Move or remove them first, or mark the branch inactive instead.");
        }
        branches.delete(branch);
        branches.flush();
    }

    private void addBlocker(List<String> blockers, String noun, String sql, Long branchId) {
        Long count = jdbc.queryForObject(sql, Long.class, branchId);
        if (count != null && count > 0) {
            blockers.add(count + " " + noun + (count == 1 ? "" : "s"));
        }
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
