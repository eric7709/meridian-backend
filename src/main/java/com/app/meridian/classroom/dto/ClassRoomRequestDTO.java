package com.app.meridian.classroom.dto;

import com.app.meridian.classroom.enums.Level;

/**
 * Payload accepted by create and update. Update only applies non-null fields.
 *
 * @param copySubjectsFromClassId create only: copy the subject structure (compulsory subjects and
 *                                optional groups) of this class, so a new class starts with a subject list
 */
public record ClassRoomRequestDTO(String name, Level level, String arm, Long formTeacherId, Long copySubjectsFromClassId, Long departmentId) {

    public ClassRoomRequestDTO(String name, Level level, String arm, Long formTeacherId) {
        this(name, level, arm, formTeacherId, null, null);
    }
}
