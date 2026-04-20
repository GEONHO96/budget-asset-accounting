package com.arca.expenditure.dto;

import com.arca.expenditure.domain.ExpenditureLine;

public record ExpenditureLineResponse(
        Long id,
        Integer lineNo,
        Long accountId,
        String accountCode,
        String accountName,
        Long departmentId,
        String departmentCode,
        Long amountMinor,
        String description
) {
    public static ExpenditureLineResponse from(ExpenditureLine line) {
        var dept = line.getDepartment();
        return new ExpenditureLineResponse(
                line.getId(),
                line.getLineNo(),
                line.getAccount().getId(),
                line.getAccount().getCode(),
                line.getAccount().getName(),
                dept != null ? dept.getId() : null,
                dept != null ? dept.getCode() : null,
                line.getAmountMinor(),
                line.getDescription()
        );
    }
}
