package com.arca.closing.domain;

import com.arca.common.entity.BaseEntity;
import com.arca.master.account.domain.Account;
import com.arca.master.department.domain.Department;
import com.arca.master.period.domain.FiscalPeriod;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 기간별 시산표 스냅샷. 월마감 시 확정. 이후 조회는 스냅샷 기준 O(1).
 *
 * <p>잔액 부호 규약 (debit-positive):
 * <ul>
 *   <li>closing = opening + debitSum − creditSum</li>
 *   <li>양수 = 차변 잔액 (자산·비용 정상)</li>
 *   <li>음수 = 대변 잔액 (부채·자본·수익 정상)</li>
 * </ul>
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "trial_balance_snapshots")
public class TrialBalanceSnapshot extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private FiscalPeriod period;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(name = "opening_balance_minor", nullable = false)
    private Long openingBalanceMinor;

    @Column(name = "debit_sum_minor", nullable = false)
    private Long debitSumMinor;

    @Column(name = "credit_sum_minor", nullable = false)
    private Long creditSumMinor;

    @Column(name = "closing_balance_minor", nullable = false)
    private Long closingBalanceMinor;

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    @Builder
    private TrialBalanceSnapshot(FiscalPeriod period, Account account, Department department,
                                  Long openingBalanceMinor, Long debitSumMinor, Long creditSumMinor,
                                  Long closingBalanceMinor, LocalDateTime generatedAt) {
        this.period = period;
        this.account = account;
        this.department = department;
        this.openingBalanceMinor = openingBalanceMinor;
        this.debitSumMinor = debitSumMinor;
        this.creditSumMinor = creditSumMinor;
        this.closingBalanceMinor = closingBalanceMinor;
        this.generatedAt = generatedAt;
    }
}
