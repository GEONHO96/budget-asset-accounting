package com.arca.expenditure.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record ExpenditureCreateRequest(

        @NotBlank @Size(max = 200)
        String title,

        @NotNull @Positive
        Long departmentId,

        @NotNull @Positive
        Long drafterId,

        /** 선택: 거래처. */
        Long vendorId,

        /** 예산 차감 기간 결정에 사용. 비어있으면 오늘 날짜 기준. */
        LocalDate paymentDueDate,

        @NotEmpty @Valid
        List<ExpenditureLineRequest> lines
) {
}
