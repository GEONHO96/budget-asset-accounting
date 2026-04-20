package com.arca.asset.dto;

import com.arca.asset.domain.DisposalType;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record AssetDisposalRequest(

        @NotNull
        LocalDate disposalDate,

        @NotNull
        DisposalType disposalType,

        /** 매각대금 (매각이 아니면 0). */
        @NotNull @PositiveOrZero
        Long disposalAmountMinor,

        @Size(max = 500)
        String reason,

        @NotNull @Positive
        Long postedById
) {
}
