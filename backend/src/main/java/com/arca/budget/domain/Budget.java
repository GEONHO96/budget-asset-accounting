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

    /**
     * 지출결의서 승인 시 예산을 선점한다.
     * <p>동시 기안으로 인한 예산 초과 집행을 막기 위해,
     * 승인 단계에서 전기(POST) 이전에 잔액에서 미리 차감해 둔다.
     *
     * @throws IllegalStateException status가 CONFIRMED가 아니면
     * @throws IllegalArgumentException 잔액이 부족하면
     */
    public void commit(long amountMinor) {
        if (status != BudgetStatus.CONFIRMED) {
            throw new IllegalStateException("CONFIRMED 상태의 예산만 선점 가능합니다: " + status);
        }
        if (amountMinor <= 0L) {
            throw new IllegalArgumentException("선점 금액은 양수여야 합니다.");
        }
        if (availableAmountMinor() < amountMinor) {
            throw new IllegalArgumentException(
                    "예산 잔액(%d)이 요청 금액(%d)보다 적습니다.".formatted(availableAmountMinor(), amountMinor));
        }
        this.committedAmountMinor += amountMinor;
    }

    /** 지출결의서 취소·반려 시 선점을 해제한다. */
    public void releaseCommit(long amountMinor) {
        if (amountMinor <= 0L) {
            throw new IllegalArgumentException("해제 금액은 양수여야 합니다.");
        }
        if (committedAmountMinor < amountMinor) {
            throw new IllegalArgumentException(
                    "선점 금액(%d)이 해제 요청 금액(%d)보다 적습니다.".formatted(committedAmountMinor, amountMinor));
        }
        this.committedAmountMinor -= amountMinor;
    }

    /**
     * 전표 전기(POST) 시 선점을 집행으로 승격한다.
     * committed에서 차감하고 executed에 가산 — 총 사용량은 변함 없음.
     */
    public void execute(long amountMinor) {
        if (amountMinor <= 0L) {
            throw new IllegalArgumentException("집행 금액은 양수여야 합니다.");
        }
        if (committedAmountMinor < amountMinor) {
            throw new IllegalArgumentException(
                    "선점 금액(%d)이 집행 요청 금액(%d)보다 적습니다.".formatted(committedAmountMinor, amountMinor));
        }
        this.committedAmountMinor -= amountMinor;
        this.executedAmountMinor += amountMinor;
    }

    /**
     * 전표 역분개 시 집행액을 해제한다. executed 차감만 할 뿐 committed로 되돌리지 않음
     * (역분개 시점에는 이미 결재·선점 단계가 지나간 상태이므로 '처음부터 없던 일'로 처리).
     */
    public void reverseExecute(long amountMinor) {
        if (amountMinor <= 0L) {
            throw new IllegalArgumentException("역분개 금액은 양수여야 합니다.");
        }
        if (executedAmountMinor < amountMinor) {
            throw new IllegalArgumentException(
                    "집행 금액(%d)이 역분개 요청 금액(%d)보다 적습니다.".formatted(executedAmountMinor, amountMinor));
        }
        this.executedAmountMinor -= amountMinor;
    }
}
