package com.arca.expenditure.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ExpenditureLineRequest(

        @NotNull @Positive
        Long accountId,

        /** 원가부서. null이면 결의서 헤더 부서로 대체. */
        Long departmentId,

        @NotNull @Positive
        Long amountMinor,

        @Size(max = 500)
        String description
) {
}
