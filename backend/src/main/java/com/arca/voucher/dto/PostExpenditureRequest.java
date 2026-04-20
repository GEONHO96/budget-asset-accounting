package com.arca.voucher.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 지출결의서 전기 요청. 결의서 id는 URL path로 받고 body에는 전기 주체만.
 */
public record PostExpenditureRequest(

        @NotNull @Positive
        Long postedById
) {
}
