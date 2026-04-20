package com.arca.voucher.repository;

import com.arca.voucher.domain.VoucherLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface VoucherLineRepository extends JpaRepository<VoucherLine, Long> {

    /**
     * 시산표 집계용 — 해당 기간의 POSTED 전표 라인만을 대상으로
     * (account, department) 별 차변·대변 합계를 집계.
     *
     * <p>REVERSED 전표는 집계에서 제외. 역분개 전표도 POSTED이므로 원본과 상쇄.
     */
    @Query("""
            SELECT new com.arca.voucher.repository.VoucherLineRepository$BalanceSum(
                l.account.id,
                l.department.id,
                COALESCE(SUM(l.debitMinor), 0L),
                COALESCE(SUM(l.creditMinor), 0L))
            FROM VoucherLine l
            WHERE l.voucher.period.id = :periodId
              AND l.voucher.status = com.arca.voucher.domain.VoucherStatus.POSTED
            GROUP BY l.account.id, l.department.id
            """)
    List<BalanceSum> sumByAccountAndDepartmentForPeriod(Long periodId);

    /** 집계 결과 값 객체. department_id 는 null 허용. */
    record BalanceSum(Long accountId, Long departmentId, Long debitSum, Long creditSum) {}
}
