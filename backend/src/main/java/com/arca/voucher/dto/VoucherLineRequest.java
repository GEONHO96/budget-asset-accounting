package com.arca.voucher.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 수기 전표 라인 입력. 차변·대변 중 정확히 한쪽만 양수여야 함.
 */
public record VoucherLineRequest(

        @NotNull
        Long accountId,

        Long departmentId,

        @NotNull @PositiveOrZero
        Long debitMinor,

        @NotNull @PositiveOrZero
        Long creditMinor,

        @Size(max = 500)
        String description
) {
}
