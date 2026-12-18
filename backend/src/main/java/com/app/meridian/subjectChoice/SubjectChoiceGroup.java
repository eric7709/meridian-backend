package com.app.meridian.subjectChoice;

import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.common.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
@Entity @Table(name = "class_subject_choice_groups")
public class SubjectChoiceGroup extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "class_id", nullable = false)
    private ClassRoom classRoom;
    @Column(nullable = false) private String name;
    @Column(name = "required_selections", nullable = false) private int requiredSelections = 1;
}
