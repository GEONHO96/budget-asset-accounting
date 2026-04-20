package com.arca.expenditure.web;

import com.arca.common.response.ApiResponse;
import com.arca.expenditure.domain.ExpenditureStatus;
import com.arca.expenditure.dto.ApprovalRequest;
import com.arca.expenditure.dto.ExpenditureCreateRequest;
import com.arca.expenditure.dto.ExpenditureResponse;
import com.arca.expenditure.service.ExpenditureService;
import com.arca.voucher.dto.PostExpenditureRequest;
import com.arca.voucher.dto.VoucherResponse;
import com.arca.voucher.service.VoucherService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/expenditures")
@RequiredArgsConstructor
public class ExpenditureController {

    private final ExpenditureService expenditureService;
    private final VoucherService voucherService;

    /** 기안 (DRAFT 생성). */
    @PostMapping
    public ApiResponse<ExpenditureResponse> create(@Valid @RequestBody ExpenditureCreateRequest req) {
        return ApiResponse.ok(expenditureService.create(req));
    }

    /** 결재 상신 (DRAFT → PENDING). */
    @PostMapping("/{id}/submit")
    public ApiResponse<ExpenditureResponse> submit(@PathVariable Long id) {
        return ApiResponse.ok(expenditureService.submit(id));
    }

    /** 승인 (PENDING → APPROVED) — 예산 committed 선점. */
    @PostMapping("/{id}/approve")
    public ApiResponse<ExpenditureResponse> approve(@PathVariable Long id,
                                                     @Valid @RequestBody ApprovalRequest req) {
        return ApiResponse.ok(expenditureService.approve(id, req));
    }

    /** 반려 (PENDING → REJECTED). */
    @PostMapping("/{id}/reject")
    public ApiResponse<ExpenditureResponse> reject(@PathVariable Long id,
                                                    @Valid @RequestBody ApprovalRequest req) {
        return ApiResponse.ok(expenditureService.reject(id, req));
    }

    /** 취소. APPROVED 상태에서 호출하면 선점 예산이 복원된다. */
    @PostMapping("/{id}/cancel")
    public ApiResponse<ExpenditureResponse> cancel(@PathVariable Long id) {
        return ApiResponse.ok(expenditureService.cancel(id));
    }

    /**
     * 전기 (APPROVED → EXECUTED). 전표가 자동 생성되고, 예산 committed → executed 이동.
     * 응답은 생성된 전표(차변 합=대변 합)와 라인 전체.
     */
    @PostMapping("/{id}/post")
    public ApiResponse<VoucherResponse> post(@PathVariable Long id,
                                              @Valid @RequestBody PostExpenditureRequest req) {
        return ApiResponse.ok(voucherService.postExpenditure(id, req.postedById()));
    }

    @GetMapping("/{id}")
    public ApiResponse<ExpenditureResponse> findOne(@PathVariable Long id) {
        return ApiResponse.ok(expenditureService.findById(id));
    }

    /** 기안자별 목록 (status 필터 선택). */
    @GetMapping
    public ApiResponse<List<ExpenditureResponse>> findList(
            @RequestParam Long drafterId,
            @RequestParam(required = false) ExpenditureStatus status) {
        return ApiResponse.ok(expenditureService.findByDrafter(drafterId, status));
    }
}
