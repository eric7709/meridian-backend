package com.app.meridian.feePayment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.app.meridian.common.BaseEntity;
import com.app.meridian.student.Student;
import com.app.meridian.term.Term;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/** One attempt to pay school fees through Paystack. Becomes a FeePayment only once Paystack confirms it. */
@Getter
@Setter
@Entity
@org.hibernate.annotations.Filter(name = "branch", condition = "(:branchId = 0 or student_id in (select s.id from students s join users u on u.id = s.user_id where u.branch_id = :branchId))")
@NoArgsConstructor
@Table(name = "online_fee_payments", uniqueConstraints = {
        @UniqueConstraint(name = "uk_online_fee_payments_open_key", columnNames = {"open_key"})})
public class OnlineFeePayment extends BaseEntity {

    public enum Status { PENDING, SUCCESS, FAILED }

    @Column(name = "reference", nullable = false, unique = true)
    private String reference;

    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    /** Plan chosen with the first payment of the term: 1, 2 or 3 payments. */
    @Column(name = "instalments", nullable = false)
    private int instalments;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status = Status.PENDING;

    @Column(name = "settled_at", nullable = true)
    private LocalDateTime settledAt;

    /**
     * "studentId:termId" while this attempt is PENDING, empty once it is settled. The unique constraint
     * makes the database itself refuse a second open checkout for the same student and term, even when two
     * requests arrive at the same moment (NULLs never clash, so settled attempts are unaffected).
     * Kept in step with status, student and term by their setters.
     */
    @Column(name = "open_key", nullable = true)
    private String openKey;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "student_id", nullable = false, foreignKey = @ForeignKey(name = "fk_online_fee_payments_student"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Student student;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "term_id", nullable = false, foreignKey = @ForeignKey(name = "fk_online_fee_payments_term"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Term term;

    public void setStatus(Status status) {
        this.status = status;
        syncOpenKey();
    }

    public void setStudent(Student student) {
        this.student = student;
        syncOpenKey();
    }

    public void setTerm(Term term) {
        this.term = term;
        syncOpenKey();
    }

    private void syncOpenKey() {
        this.openKey = status == Status.PENDING && student != null && term != null
                ? student.getId() + ":" + term.getId() : null;
    }
}
