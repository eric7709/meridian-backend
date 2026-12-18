package com.app.meridian.feePayment;

import com.app.meridian.common.BaseEntity;
import com.app.meridian.student.Student;
import com.app.meridian.term.Term;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** How a student has chosen to pay one term's fee: in 1 (single), 2 (double) or 3 (triple) payments. */
@Getter
@Setter
@Entity
@org.hibernate.annotations.Filter(name = "branch", condition = "(:branchId = 0 or student_id in (select s.id from students s join users u on u.id = s.user_id where u.branch_id = :branchId))")
@NoArgsConstructor
@Table(name = "fee_plans", uniqueConstraints = {
        @UniqueConstraint(name = "uk_fee_plans_student_term", columnNames = {"student_id", "term_id"})})
public class FeePlan extends BaseEntity {

    @Column(name = "instalments", nullable = false)
    private int instalments;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, foreignKey = @ForeignKey(name = "fk_fee_plans_student"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "term_id", nullable = false, foreignKey = @ForeignKey(name = "fk_fee_plans_term"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Term term;
}
