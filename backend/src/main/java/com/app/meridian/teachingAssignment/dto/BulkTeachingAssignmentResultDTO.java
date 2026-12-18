package com.app.meridian.teachingAssignment.dto;

import java.util.List;

/** {@code skipped} holds the names of teachers who already had this exact assignment. */
public record BulkTeachingAssignmentResultDTO(int created, List<String> skipped) {
}
