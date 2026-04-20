package com.arca.budget.dto;

import com.arca.budget.domain.Budget;
import com.arca.budget.domain.BudgetStatus;

public record BudgetResponse(
        Long id,
        Integer fiscalYear,
        Integer periodMonth,
        Long departmentId,
        String departmentCode,
        String departmentName,
        Long accountId,
        String accountCode,
        String accountName,
        Long initialAmountMinor,
        Long adjustedAmountMinor,
        Long executedAmountMinor,
        Long committedAmountMinor,
        Long availableAmountMinor,
        BudgetStatus status
) {
    public static BudgetResponse from(Budget b) {
        return new BudgetResponse(
                b.getId(),
                b.getFiscalYear(),
                b.getPeriodMonth(),
                b.getDepartment().getId(),
                b.getDepartment().getCode(),
                b.getDepartment().getName(),
                b.getAccount().getId(),
                b.getAccount().getCode(),
                b.getAccount().getName(),
                b.getInitialAmountMinor(),
                b.getAdjustedAmountMinor(),
                b.getExecutedAmountMinor(),
                b.getCommittedAmountMinor(),
                b.availableAmountMinor(),
                b.getStatus()
        );
    }
}
