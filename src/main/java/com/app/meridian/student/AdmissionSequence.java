package com.app.meridian.student;

import com.app.meridian.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Last serial handed out for one admission year in one department (the "135" in 2022514135). */
@Getter
@Setter
@Entity
@NoArgsConstructor
@Table(name = "admission_sequences", uniqueConstraints = {
        @UniqueConstraint(name = "uk_admission_sequences_year_code", columnNames = {"admission_year", "department_code"})})
public class AdmissionSequence extends BaseEntity {

    @Column(name = "admission_year", nullable = false)
    private int admissionYear;

    @Column(name = "department_code", nullable = false, length = 3)
    private String departmentCode;

    @Column(name = "last_serial", nullable = false)
    private int lastSerial;
}
