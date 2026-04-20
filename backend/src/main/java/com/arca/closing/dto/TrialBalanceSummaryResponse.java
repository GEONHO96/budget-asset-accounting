package com.arca.closing.dto;

import java.util.List;

/**
 * 시산표 총괄 응답. 전체 균형 여부를 한눈에 볼 수 있게 구성.
 */
public record TrialBalanceSummaryResponse(
        Long periodId,
        int fiscalYear,
        int periodMonth,
        Long totalDebitMinor,
        Long totalCreditMinor,
        /** 차변·대변 총합이 일치하는가 (회계 불변조건). */
        boolean balanced,
        int rowCount,
        List<TrialBalanceSnapshotResponse> snapshots
) {
    public static TrialBalanceSummaryResponse of(
            Long periodId, int year, int month,
            List<TrialBalanceSnapshotResponse> snapshots) {
        long debit = snapshots.stream().mapToLong(TrialBalanceSnapshotResponse::debitSumMinor).sum();
        long credit = snapshots.stream().mapToLong(TrialBalanceSnapshotResponse::creditSumMinor).sum();
        return new TrialBalanceSummaryResponse(
                periodId, year, month, debit, credit, debit == credit,
                snapshots.size(), snapshots);
    }
}
