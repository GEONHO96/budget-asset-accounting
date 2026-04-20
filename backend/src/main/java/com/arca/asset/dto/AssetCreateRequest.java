package com.arca.asset.dto;

import com.arca.asset.domain.DepreciationMethod;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record AssetCreateRequest(

        @NotBlank @Size(max = 200)
        String name,

        @NotNull @Positive
        Long categoryId,

        @NotNull @Positive
        Long departmentId,

        @NotNull
        LocalDate acquisitionDate,

        @NotNull @Positive
        Long acquisitionCostMinor,

        @NotNull @PositiveOrZero
        Long residualValueMinor,

        /** null이면 카테고리 기본값 사용. */
        @Positive
        Integer usefulLifeMonths,

        /** null이면 카테고리 기본값 사용. */
        DepreciationMethod depreciationMethod,

        /** 취득 전표 source로 연계할 지출결의서 id (선택). */
        Long sourceExpenditureId
) {
}
