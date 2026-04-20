package com.arca.budget.dto;

import jakarta.validation.constraints.*;

/**
 * 예산 편성 요청. 한 건(부서 × 계정 × 월) 단위로 등록.
 */
public record BudgetCreateRequest(

        @NotNull @Min(2000) @Max(9999)
        Integer fiscalYear,

        @NotNull @Min(1) @Max(12)
        Integer periodMonth,

        @NotNull @Positive
        Long departmentId,

        @NotNull @Positive
        Long accountId,

        @NotNull @PositiveOrZero
        Long initialAmountMinor
) {
}
