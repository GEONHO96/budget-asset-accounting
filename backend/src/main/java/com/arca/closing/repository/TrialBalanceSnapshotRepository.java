package com.arca.closing.repository;

import com.arca.closing.domain.TrialBalanceSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface TrialBalanceSnapshotRepository extends JpaRepository<TrialBalanceSnapshot, Long> {

    List<TrialBalanceSnapshot> findByPeriodIdOrderByAccount_CodeAsc(Long periodId);

    long countByPeriodId(Long periodId);

    /**
     * 해당 (account, dept) 조합의 가장 최근 스냅샷 — 직전 기간의 closing을 opening으로 사용.
     * department 가 null 인 전사 행도 NULL-safe 로 조회.
     */
    @Query("""
            SELECT s FROM TrialBalanceSnapshot s
             WHERE s.account.id = :accountId
               AND (:departmentId IS NULL AND s.department IS NULL
                    OR s.department.id = :departmentId)
               AND s.period.id < :periodId
             ORDER BY s.period.id DESC
            """)
    List<TrialBalanceSnapshot> findPriorSnapshots(Long accountId, Long departmentId, Long periodId);

    default Optional<TrialBalanceSnapshot> findLatestBefore(Long accountId, Long departmentId,
                                                              Long periodId) {
        return findPriorSnapshots(accountId, departmentId, periodId).stream().findFirst();
    }

    /**
     * 연결산용 — 해당 연도 모든 월 스냅샷 중 특정 account_type 필터 적용 후
     * account_id 별 debit/credit 합. 수익(REVENUE) / 비용(EXPENSE) 을 뽑아
     * 당기순손익을 계산하는 데 사용.
     */
    @Query("""
            SELECT new com.arca.closing.repository.TrialBalanceSnapshotRepository$AccountTypeSum(
                s.account.id,
                COALESCE(SUM(s.debitSumMinor), 0L),
                COALESCE(SUM(s.creditSumMinor), 0L))
             FROM TrialBalanceSnapshot s
            WHERE s.period.fiscalYear = :fiscalYear
              AND s.account.accountType = :accountType
            GROUP BY s.account.id
            """)
    List<AccountTypeSum> sumByAccountForYearAndType(Integer fiscalYear,
                                                     com.arca.master.account.domain.AccountType accountType);

    record AccountTypeSum(Long accountId, Long debitSum, Long creditSum) {}
}
