package com.app.meridian.subjectChoice;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import com.app.meridian.subjectChoice.dto.*;
import lombok.RequiredArgsConstructor;

@RestController @RequiredArgsConstructor @RequestMapping("/api/meridian/class-subjects")
public class SubjectChoiceController {
    private final SubjectChoiceService service;
    @GetMapping("/{classId}") @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT','TEACHER')")
    public SubjectChoiceConfigResponse get(@PathVariable Long classId) { return service.getConfig(classId); }
    @PutMapping("/{classId}") @PreAuthorize("hasAnyRole('ADMIN','IT_SUPPORT')")
    public SubjectChoiceConfigResponse save(@PathVariable Long classId, @RequestBody SubjectChoiceConfigRequest request) { return service.saveConfig(classId, request); }
    @GetMapping("/me") @PreAuthorize("hasRole('STUDENT')")
    public StudentSubjectChoiceResponse mine() { return service.getMyChoices(); }
    @PostMapping("/me") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasRole('STUDENT')")
    public StudentSubjectChoiceResponse submit(@RequestBody SubmitStudentSubjectChoicesRequest request) { return service.submitMyChoices(request); }
}
