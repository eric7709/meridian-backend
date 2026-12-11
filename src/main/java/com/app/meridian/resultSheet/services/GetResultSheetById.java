package com.app.meridian.resultSheet.services;

import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.resultSheet.ResultSheet;
import com.app.meridian.resultSheet.ResultSheetRepository;
import com.app.meridian.utils.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GetResultSheetById {

    private final ResultSheetRepository resultSheetRepository;
    private final com.app.meridian.utils.AccessScope accessScope;

    @Transactional(readOnly = true)
    public ResultSheet get(Long id) {
        ValidationUtils.requireNonNull(id, "ResultSheet ID");
        com.app.meridian.resultSheet.ResultSheet sheet = resultSheetRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("ResultSheet not found"));
        Long staffId = accessScope.teacherStaffIdOrNull(); // null for admins, 403 for non-staff
        if (staffId != null && (sheet.getAssignment().getTeacher() == null
                || !staffId.equals(sheet.getAssignment().getTeacher().getId()))) {
            throw new com.app.meridian.exceptions.ForbiddenException("You can only view sheets for your own classes");
        }
        return sheet;
    }
}
