package com.app.meridian.announcement.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A ready-made set of people (a class, a subject's teachers, ...) the admin can address in one click. */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AnnouncementGroupDTO {

    private String key;
    private String label;
    /** CLASS_STUDENTS, CLASS_TEACHERS, SUBJECT_TEACHERS or DEPARTMENT_TEACHERS. */
    private String kind;
    private List<AnnouncementRecipientDTO> members;
}
