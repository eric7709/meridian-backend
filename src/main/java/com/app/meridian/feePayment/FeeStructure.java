package com.app.meridian.feePayment;

import java.math.BigDecimal;
import com.app.meridian.classroom.enums.Level;
import com.app.meridian.common.BaseEntity;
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
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/**
 * What a student in one class level owes for one term. Without it there is no such thing as a
 * balance, a part payment or an unpaid student: payments alone only say what came in.
 */
@Getter
@Setter
@Entity
@jakarta.persistence.EntityListeners(com.app.meridian.branch.BranchStamp.class)
@org.hibernate.annotations.Filter(name = "branch", condition = "(:branchId = 0 or branch_id = :branchId)")
@NoArgsConstructor
@Table(name = "fee_structures", uniqueConstraints = {
        @UniqueConstraint(name = "uk_fee_structures_term_level_branch", columnNames = {"term_id", "level", "branch_id"})})
public class FeeStructure extends BaseEntity implements com.app.meridian.branch.BranchStamp.Owned {

    @jakarta.persistence.Column(name = "branch_id", updatable = false)
    private Long branchId;


    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "level", nullable = false)
    private Level level;

    @NotNull
    @Column(name = "amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "term_id", nullable = false, foreignKey = @ForeignKey(name = "fk_fee_structures_term"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    @NotNull
    private Term term;
}
