package com.app.meridian.teachingAssignment.dto;

import java.util.List;

/** Assigns several teachers to the same subject, class and session in one go. */
public record BulkTeachingAssignmentRequestDTO(List<Long> teacherIds, Long subjectId, Long classId, Long sessionId) {
}
