package com.app.meridian.subjectChoice;

import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.common.BaseEntity;
import com.app.meridian.subject.Subject;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
@Entity @Table(name = "class_subject_offerings", uniqueConstraints = @UniqueConstraint(columnNames = {"class_id", "subject_id"}))
public class ClassSubjectOffering extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "class_id", nullable = false)
    private ClassRoom classRoom;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "choice_group_id")
    private SubjectChoiceGroup choiceGroup;
    @Column(name = "is_compulsory", nullable = false) private boolean compulsory;
}
