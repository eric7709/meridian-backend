package com.app.meridian.branch;

import com.app.meridian.exceptions.BadRequestException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/meridian/branches")
@RequiredArgsConstructor
public class BranchController {
    private final BranchRepository branches;

    public record BranchDTO(Long id, String name) {}

    @GetMapping
    public List<BranchDTO> list() {
        long own = BranchContext.current();
        return branches.findAll().stream().filter(b -> own == 0 || b.getId() == own)
                .map(b -> new BranchDTO(b.getId(), b.getName())).toList();
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPERADMIN')")
    public BranchDTO create(@RequestBody BranchDTO request) {
        if (request.name() == null || request.name().isBlank()) throw new BadRequestException("Name is required");
        Branch branch = new Branch();
        branch.setName(request.name().trim());
        branch = branches.save(branch);
        return new BranchDTO(branch.getId(), branch.getName());
    }
}
