package com.arca.budget.domain;

import com.arca.common.entity.BaseEntity;
import com.arca.master.account.domain.Account;
import com.arca.master.department.domain.Department;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 예산 편성 엔티티 (부서 × 계정과목 × 연월).
 * <p>
 * 금액 상태 3층 구조:
 * <ul>
 *   <li>{@code initialAmount} — 편성 최초 금액 (불변 기준선)</li>
 *   <li>{@code adjustedAmount} — 조정 반영 후 현재 사용 가능 총액</li>
 *   <li>{@code executedAmount} + {@code committedAmount} — 이미 쓴 / 선점된 금액</li>
 * </ul>
 * 잔액 = {@code adjustedAmount − executedAmount − committedAmount}.
 * <p>
 * {@code committed}는 지출결의서가 <b>승인</b>되었지만 아직 <b>전기</b>되지 않은 금액.
 * 이 단계에서 이미 예산을 차감하지 않으면 동시 기안 시 예산 초과가 발생한다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "budgets")
public class Budget extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "fiscal_year", nullable = false)
    private Integer fiscalYear;

    @Column(name = "period_month", nullable = false)
    private Integer periodMonth;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Column(name = "initial_amount_minor", nullable = false)
    private Long initialAmountMinor;

    @Column(name = "adjusted_amount_minor", nullable = false)
    private Long adjustedAmountMinor;

    @Column(name = "executed_amount_minor", nullable = false)
    private Long executedAmountMinor;

    @Column(name = "committed_amount_minor", nullable = false)
    private Long committedAmountMinor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BudgetStatus status;

    @Builder
    private Budget(Integer fiscalYear, Integer periodMonth,
                   Department department, Account account,
                   Long initialAmountMinor, BudgetStatus status) {
        this.fiscalYear = fiscalYear;
        this.periodMonth = periodMonth;
        this.department = department;
        this.account = account;
        this.initialAmountMinor = initialAmountMinor;
        this.adjustedAmountMinor = initialAmountMinor;
        this.executedAmountMinor = 0L;
        this.committedAmountMinor = 0L;
        this.status = status == null ? BudgetStatus.DRAFT : status;
    }

    /** 잔여 사용 가능액. */
    public long availableAmountMinor() {
        return adjustedAmountMinor - executedAmountMinor - committedAmountMinor;
    }

    public double executionRate() {
        if (adjustedAmountMinor == 0L) return 0.0;
        return (double) executedAmountMinor / adjustedAmountMinor;
    }
}
