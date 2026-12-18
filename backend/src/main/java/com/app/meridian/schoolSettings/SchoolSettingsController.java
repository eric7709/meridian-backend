package com.app.meridian.schoolSettings;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.app.meridian.schoolSettings.dto.ModulesRequestDTO;
import com.app.meridian.schoolSettings.dto.SchoolSettingsRequestDTO;
import com.app.meridian.schoolSettings.dto.SchoolSettingsResponseDTO;
import com.app.meridian.schoolSettings.services.GetSchoolSettings;
import com.app.meridian.schoolSettings.services.UpdateSchoolSettings;
import com.app.meridian.schoolSettings.services.SetSchoolLogo;
import com.app.meridian.schoolSettings.utils.SchoolSettingsMapper;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/settings")
public class SchoolSettingsController {

    private final GetSchoolSettings getSchoolSettings;
    private final UpdateSchoolSettings updateSchoolSettings;
    private final SetSchoolLogo setSchoolLogo;
    private final SchoolSettingsMapper schoolSettingsMapper;

    @GetMapping
    public SchoolSettingsResponseDTO get() {
        return schoolSettingsMapper.toResponse(getSchoolSettings.get());
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public SchoolSettingsResponseDTO update(@RequestBody SchoolSettingsRequestDTO request) {
        return schoolSettingsMapper.toResponse(updateSchoolSettings.update(request));
    }

    @PutMapping("/academic")
    @PreAuthorize("hasRole('ADMIN')")
    public SchoolSettingsResponseDTO academic(@RequestBody SchoolSettingsRequestDTO request) {
        return schoolSettingsMapper.toResponse(updateSchoolSettings.update(request));
    }

    @PutMapping("/modules")
    @PreAuthorize("hasRole('ADMIN')")
    public SchoolSettingsResponseDTO modules(@RequestBody ModulesRequestDTO request) {
        return schoolSettingsMapper.toResponse(updateSchoolSettings.updateModules(request));
    }

    /** Sets (or, with a blank link, removes) the logo from a link the frontend already uploaded. */
    @PatchMapping("/logo")
    @PreAuthorize("hasRole('ADMIN')")
    public SchoolSettingsResponseDTO logo(@RequestBody com.app.meridian.media.dto.ImageUrlRequestDTO request) {
        return schoolSettingsMapper.toResponse(setSchoolLogo.set(request.imageUrl()));
    }
}
