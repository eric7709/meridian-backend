package com.app.meridian.student;

import com.app.meridian.common.BaseEntity;
import com.app.meridian.student.enums.GuardianTitle;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** One parent or guardian of a student. A student can have any number of them. */
@Getter
@Setter
@Entity
@NoArgsConstructor
@Table(name = "student_guardians")
public class StudentGuardian extends BaseEntity {

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "title", nullable = false)
    private GuardianTitle title;

    @NotNull
    @Column(name = "full_name", nullable = false)
    private String fullName;

    @NotNull
    @Column(name = "phone", nullable = false)
    private String phone;

    @Column(name = "email", nullable = true)
    private String email;

    @Column(name = "occupation", nullable = true)
    private String occupation;

    @Column(name = "address", nullable = true)
    private String address;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, foreignKey = @ForeignKey(name = "fk_student_guardians_student"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Student student;
}
