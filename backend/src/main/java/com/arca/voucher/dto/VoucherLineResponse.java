package com.arca.voucher.dto;

import com.arca.voucher.domain.VoucherLine;

public record VoucherLineResponse(
        Long id,
        Integer lineNo,
        Long accountId,
        String accountCode,
        String accountName,
        Long departmentId,
        Long debitMinor,
        Long creditMinor,
        String description
) {
    public static VoucherLineResponse from(VoucherLine line) {
        var dept = line.getDepartment();
        return new VoucherLineResponse(
                line.getId(),
                line.getLineNo(),
                line.getAccount().getId(),
                line.getAccount().getCode(),
                line.getAccount().getName(),
                dept != null ? dept.getId() : null,
                line.getDebitMinor(),
                line.getCreditMinor(),
                line.getDescription()
        );
    }
}
