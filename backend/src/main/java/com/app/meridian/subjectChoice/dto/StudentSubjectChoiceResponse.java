package com.app.meridian.subjectChoice.dto;
import java.util.List;
public record StudentSubjectChoiceResponse(Long enrollmentId, String className, String sessionLabel, boolean submitted, List<SubjectChoiceConfigResponse.SubjectItem> compulsorySubjects, List<SubjectChoiceConfigResponse.ChoiceGroup> groups, List<Long> selectedSubjectIds) {}
