package com.arca.voucher.dto;

import com.arca.voucher.domain.Voucher;
import com.arca.voucher.domain.VoucherSourceType;
import com.arca.voucher.domain.VoucherStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record VoucherResponse(
        Long id,
        String voucherNo,
        Long periodId,
        LocalDate voucherDate,
        VoucherSourceType sourceType,
        Long sourceId,
        String description,
        Long totalDebitMinor,
        Long totalCreditMinor,
        VoucherStatus status,
        LocalDateTime postedAt,
        Long postedById,
        Long reversesVoucherId,
        Long reversedByVoucherId,
        List<VoucherLineResponse> lines
) {
    public static VoucherResponse from(Voucher v) {
        return new VoucherResponse(
                v.getId(),
                v.getVoucherNo(),
                v.getPeriod().getId(),
                v.getVoucherDate(),
                v.getSourceType(),
                v.getSourceId(),
                v.getDescription(),
                v.getTotalDebitMinor(),
                v.getTotalCreditMinor(),
                v.getStatus(),
                v.getPostedAt(),
                v.getPostedBy() != null ? v.getPostedBy().getId() : null,
                v.getReversesVoucherId(),
                v.getReversedByVoucherId(),
                v.getLines().stream().map(VoucherLineResponse::from).toList()
        );
    }
}
