package com.app.meridian.classroom.utils;

import java.util.List;
import java.util.Locale;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.classroom.dto.ClassRoomResponseDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ClassRoomMapper {

    @Mapping(target = "classKey", expression = "java(buildClassKey(entity))")
    @Mapping(target = "departmentId", source = "department.id")
    @Mapping(target = "departmentName", source = "department.name")
    @Mapping(target = "formTeacherId", source = "formTeacher.id")
    @Mapping(target = "formTeacherName", source = "formTeacher.user.fullName")
    ClassRoomResponseDTO toResponse(ClassRoom entity);

    List<ClassRoomResponseDTO> mapAllToResponse(List<ClassRoom> entities);

    /**
     * Builds the compact searchable class label (for example, JSS1A).
     * Some existing classroom names already contain their arm (for example,
     * "JSS1 A"), so remove that trailing arm before appending it once.
     */
    default String buildClassKey(ClassRoom entity) {
        if (entity == null || entity.getName() == null) return "";
        String name = entity.getName().trim();
        String arm = entity.getArm() == null ? "" : entity.getArm().trim();
        if (arm.isEmpty()) return name.replaceAll("\\s+", "");
        String compactName = name.replaceAll("\\s+", "");
        String normalizedArm = arm.replaceAll("\\s+", "");
        String upperArm = normalizedArm.toUpperCase(Locale.ROOT);
        // Some legacy classroom names already contain the arm more than once
        // (for example, "JSS1 FF" with arm "F"). Strip every trailing copy,
        // then append exactly one canonical arm.
        while (!normalizedArm.isEmpty()
                && compactName.toUpperCase(Locale.ROOT).endsWith(upperArm)) {
            compactName = compactName.substring(0, compactName.length() - normalizedArm.length());
        }
        return compactName + normalizedArm;
    }
}
