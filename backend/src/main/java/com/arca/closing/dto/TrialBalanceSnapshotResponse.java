package com.arca.closing.dto;

import com.arca.closing.domain.TrialBalanceSnapshot;
import com.arca.master.account.domain.NormalBalance;

import java.time.LocalDateTime;

public record TrialBalanceSnapshotResponse(
        Long id,
        Long periodId,
        Long accountId,
        String accountCode,
        String accountName,
        NormalBalance accountNormalBalance,
        Long departmentId,
        String departmentCode,
        Long openingBalanceMinor,
        Long debitSumMinor,
        Long creditSumMinor,
        Long closingBalanceMinor,
        LocalDateTime generatedAt
) {
    public static TrialBalanceSnapshotResponse from(TrialBalanceSnapshot s) {
        var dept = s.getDepartment();
        return new TrialBalanceSnapshotResponse(
                s.getId(),
                s.getPeriod().getId(),
                s.getAccount().getId(),
                s.getAccount().getCode(),
                s.getAccount().getName(),
                s.getAccount().getNormalBalance(),
                dept != null ? dept.getId() : null,
                dept != null ? dept.getCode() : null,
                s.getOpeningBalanceMinor(),
                s.getDebitSumMinor(),
                s.getCreditSumMinor(),
                s.getClosingBalanceMinor(),
                s.getGeneratedAt()
        );
    }
}
