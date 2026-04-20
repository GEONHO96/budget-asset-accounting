package com.arca.expenditure.dto;

import com.arca.expenditure.domain.Expenditure;
import com.arca.expenditure.domain.ExpenditureStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ExpenditureResponse(
        Long id,
        String docNo,
        String title,
        Long departmentId,
        String departmentName,
        Long drafterId,
        String drafterName,
        Long vendorId,
        String vendorName,
        Long totalAmountMinor,
        LocalDate paymentDueDate,
        ExpenditureStatus status,
        LocalDateTime submittedAt,
        Long postedVoucherId,
        List<ExpenditureLineResponse> lines
) {
    public static ExpenditureResponse from(Expenditure e) {
        var vendor = e.getVendor();
        return new ExpenditureResponse(
                e.getId(),
                e.getDocNo(),
                e.getTitle(),
                e.getDepartment().getId(),
                e.getDepartment().getName(),
                e.getDrafter().getId(),
                e.getDrafter().getName(),
                vendor != null ? vendor.getId() : null,
                vendor != null ? vendor.getName() : null,
                e.getTotalAmountMinor(),
                e.getPaymentDueDate(),
                e.getStatus(),
                e.getSubmittedAt(),
                e.getPostedVoucherId(),
                e.getLines().stream().map(ExpenditureLineResponse::from).toList()
        );
    }
}
