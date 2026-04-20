package com.arca.voucher.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * 수기 전표 생성 요청. source_type = MANUAL 로 자동 셋.
 */
public record VoucherCreateRequest(

        @NotNull
        LocalDate voucherDate,

        @Size(max = 500)
        String description,

        @NotEmpty @Valid
        List<VoucherLineRequest> lines,

        /** 전기 주체. 실제로는 SecurityContext에서 꺼내야 함. */
        @NotNull
        Long postedById
) {
}
