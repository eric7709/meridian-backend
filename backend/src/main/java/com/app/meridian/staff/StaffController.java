package com.app.meridian.staff;

import com.app.meridian.common.PageResponse;
import com.app.meridian.staff.dto.StaffRequestDTO;
import com.app.meridian.staff.dto.StaffRegistrationRequestDTO;
import com.app.meridian.staff.dto.StaffResponseDTO;
import com.app.meridian.staff.dto.StaffSearchCriteria;
import com.app.meridian.staff.services.CreateStaff;
import com.app.meridian.staff.services.DeleteStaff;
import com.app.meridian.staff.services.GetStaffById;
import com.app.meridian.staff.services.GetCurrentStaff;
import com.app.meridian.staff.services.RegisterStaff;
import com.app.meridian.staff.services.SearchStaff;
import com.app.meridian.staff.services.SetStaffStatus;
import com.app.meridian.staff.services.UpdateStaff;
import com.app.meridian.staff.utils.StaffMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/staff")
public class StaffController {

    private final CreateStaff createStaff;
    private final RegisterStaff registerStaff;
    private final UpdateStaff updateStaff;
    private final DeleteStaff deleteStaff;
    private final GetStaffById getStaffById;
    private final GetCurrentStaff getCurrentStaff;
    private final SearchStaff searchStaff;
    private final SetStaffStatus setStaffStatus;
    private final com.app.meridian.staff.services.SetStaffImage setStaffImage;
    private final StaffMapper staffMapper;

    /** Creates the login account and staff profile together; staff number/password are generated. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT','SUPERADMIN')")
    public StaffResponseDTO register(@RequestBody StaffRegistrationRequestDTO request) {
        return staffMapper.toResponse(registerStaff.register(request));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT')")
    public StaffResponseDTO create(@RequestBody StaffRequestDTO request) {
        return staffMapper.toResponse(createStaff.create(request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN','IT_SUPPORT')")
    public PageResponse<StaffResponseDTO> search(StaffSearchCriteria criteria) {
        Page<Staff> page = searchStaff.search(criteria);
        return PageResponse.of(page, staffMapper::toResponse);
    }

    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN','IT_SUPPORT','SUPERADMIN')")
    public StaffResponseDTO getCurrent() {
        return staffMapper.toResponse(getCurrentStaff.get());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN','IT_SUPPORT')")
    public StaffResponseDTO get(@PathVariable Long id) {
        return staffMapper.toResponse(getStaffById.get(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT')")
    public StaffResponseDTO update(@PathVariable Long id, @RequestBody StaffRequestDTO request) {
        return staffMapper.toResponse(updateStaff.update(id, request));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public StaffResponseDTO setStatus(@PathVariable Long id, @RequestParam boolean active) {
        return staffMapper.toResponse(setStaffStatus.set(id, active));
    }

    /** Sets (or, with a blank link, removes) the photo from a link the frontend already uploaded. */
    @PatchMapping("/{id}/image")
    @PreAuthorize("hasRole('ADMIN')")
    public StaffResponseDTO setImage(@PathVariable Long id, @RequestBody com.app.meridian.media.dto.ImageUrlRequestDTO request) {
        return staffMapper.toResponse(setStaffImage.set(id, request.imageUrl()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@PathVariable Long id) {
        deleteStaff.delete(id);
    }
}
