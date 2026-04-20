package com.arca.voucher.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ReverseRequest(

        @NotNull @Positive
        Long postedById,

        @Size(max = 500)
        String reason
) {
}
