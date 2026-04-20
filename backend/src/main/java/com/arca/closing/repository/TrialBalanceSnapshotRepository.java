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
}
