package com.app.meridian.subjectChoice.dto;
import java.util.List;
public record SubjectChoiceConfigResponse(Long classId, List<SubjectItem> compulsorySubjects, List<ChoiceGroup> groups) {
    public record SubjectItem(Long id, String name, String code) {}
    public record ChoiceGroup(Long id, String name, int requiredSelections, List<SubjectItem> subjects) {}
}
