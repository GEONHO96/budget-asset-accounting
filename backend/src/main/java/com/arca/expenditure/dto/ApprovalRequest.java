package com.arca.expenditure.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ApprovalRequest(

        @NotNull @Positive
        Long approverId,

        @Size(max = 500)
        String comment
) {
}
