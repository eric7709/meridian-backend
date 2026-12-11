package com.app.meridian.subjectChoice;

import com.app.meridian.common.BaseEntity;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.subject.Subject;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
@Entity @Table(name = "student_subject_registrations", uniqueConstraints = @UniqueConstraint(columnNames = {"enrollment_id", "subject_id"}))
public class StudentSubjectRegistration extends BaseEntity {
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "enrollment_id", nullable = false)
    private Enrollment enrollment;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;
    @Column(name = "is_compulsory", nullable = false) private boolean compulsory;
}
