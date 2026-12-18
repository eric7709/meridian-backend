package com.app.meridian.timetableSlot.utils;

import java.util.List;
import java.util.ArrayList;
import java.util.stream.Collectors;
import com.app.meridian.timetableSlot.TimetableSlot;
import com.app.meridian.teachingAssignment.TeachingAssignment;
import com.app.meridian.timetableSlot.dto.TimetableSlotResponseDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface TimetableSlotMapper {
    @Mapping(target = "assignmentId", source = "assignment.id")
    @Mapping(target = "termId", source = "term.id")
    @Mapping(target = "subjectName", source = "assignment.subject.name")
    @Mapping(target = "className", source = "assignment.classRoom.name")
    @Mapping(target = "teacherName", expression = "java(teacherNames(entity).stream().collect(java.util.stream.Collectors.joining(\", \")))")
    @Mapping(target = "assignmentIds", expression = "java(allAssignments(entity).stream().map(TeachingAssignment::getId).toList())")
    @Mapping(target = "teacherNames", expression = "java(teacherNames(entity))")
    TimetableSlotResponseDTO toResponse(TimetableSlot entity);

    List<TimetableSlotResponseDTO> mapAllToResponse(List<TimetableSlot> entities);

    default List<TeachingAssignment> allAssignments(TimetableSlot slot) {
        List<TeachingAssignment> result = new ArrayList<>();
        if (slot.getAssignment() != null) result.add(slot.getAssignment());
        if (slot.getAdditionalAssignments() != null) result.addAll(slot.getAdditionalAssignments());
        return result;
    }
    default List<String> teacherNames(TimetableSlot slot) {
        return allAssignments(slot).stream().map(a -> a.getTeacher().getUser().getFullName()).distinct().toList();
    }
}
