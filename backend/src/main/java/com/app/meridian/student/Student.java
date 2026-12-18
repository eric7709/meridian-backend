package com.app.meridian.student;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.common.BaseEntity;
import com.app.meridian.department.Department;
import com.app.meridian.student.enums.Gender;
import com.app.meridian.student.enums.StudentStatus;
import com.app.meridian.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Getter
@Setter
@Entity
@org.hibernate.annotations.Filter(name = "branch", condition = "(:branchId = 0 or user_id in (select u.id from users u where u.branch_id = :branchId))")
@NoArgsConstructor
@Table(name = "students")
public class Student extends BaseEntity {

    @Column(name = "student_no", nullable = true, unique = true)
    private String studentNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = true)
    private Gender gender;

    @Column(name = "dob", nullable = true)
    private LocalDate dob;

    @Column(name = "phone", nullable = true)
    private String phone;

    @Column(name = "guardian_name", nullable = true)
    private String guardianName;

    @Column(name = "guardian_phone", nullable = true)
    private String guardianPhone;

    /** Year the student was admitted; the first four digits of the admission number. */
    @Column(name = "admission_year", nullable = true)
    private Integer admissionYear;

    @Column(name = "nationality", nullable = true)
    private String nationality;

    @Column(name = "state_of_origin", nullable = true)
    private String stateOfOrigin;

    @Column(name = "lga_of_origin", nullable = true)
    private String lgaOfOrigin;

    @Column(name = "religion", nullable = true)
    private String religion;

    @Column(name = "home_address", nullable = true)
    private String homeAddress;

    @Column(name = "place_of_birth", nullable = true)
    private String placeOfBirth;

    @Column(name = "hometown", nullable = true)
    private String hometown;

    @Column(name = "residential_state", nullable = true)
    private String residentialState;

    @Column(name = "residential_lga", nullable = true)
    private String residentialLga;

    @Column(name = "residential_city", nullable = true)
    private String residentialCity;

    @Column(name = "blood_group", nullable = true)
    private String bloodGroup;

    @Column(name = "genotype", nullable = true)
    private String genotype;

    @Column(name = "medical_notes", nullable = true, length = 1000)
    private String medicalNotes;

    @Column(name = "previous_school", nullable = true)
    private String previousSchool;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private StudentStatus status;

    @OneToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_students_user"), unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @NotNull
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "department_id", nullable = true, foreignKey = @ForeignKey(name = "fk_students_department"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private Department department;

    @OneToMany(mappedBy = "student", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("id ASC")
    private List<StudentGuardian> guardians = new ArrayList<>();

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "currentClass_id", nullable = true, foreignKey = @ForeignKey(name = "fk_students_currentClass"))
    @OnDelete(action = OnDeleteAction.SET_NULL)
    private ClassRoom currentClass;

}
