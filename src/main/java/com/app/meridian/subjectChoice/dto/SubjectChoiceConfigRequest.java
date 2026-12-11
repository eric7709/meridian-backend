package com.app.meridian.subjectChoice.dto;
import java.util.List;
public record SubjectChoiceConfigRequest(List<Long> compulsorySubjectIds, List<ChoiceGroupRequest> groups) {
    public record ChoiceGroupRequest(String name, int requiredSelections, List<Long> subjectIds) {}
}
