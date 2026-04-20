package com.arca.voucher.web;

import com.arca.common.response.ApiResponse;
import com.arca.voucher.dto.ReverseRequest;
import com.arca.voucher.dto.VoucherCreateRequest;
import com.arca.voucher.dto.VoucherResponse;
import com.arca.voucher.service.VoucherService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/vouchers")
@RequiredArgsConstructor
public class VoucherController {

    private final VoucherService voucherService;

    /** 수기 전표 입력 (회계 담당자). 저장과 동시에 POSTED 상태. */
    @PostMapping
    public ApiResponse<VoucherResponse> createManual(@Valid @RequestBody VoucherCreateRequest req) {
        return ApiResponse.ok(voucherService.createManual(req));
    }

    /** 역분개. POSTED 전표만 가능. 원본은 REVERSED로, 새 전표는 POSTED로. */
    @PostMapping("/{id}/reverse")
    public ApiResponse<VoucherResponse> reverse(@PathVariable Long id,
                                                 @Valid @RequestBody ReverseRequest req) {
        return ApiResponse.ok(voucherService.reverse(id, req.postedById(), req.reason()));
    }

    @GetMapping("/{id}")
    public ApiResponse<VoucherResponse> findOne(@PathVariable Long id) {
        return ApiResponse.ok(voucherService.findById(id));
    }

    @GetMapping
    public ApiResponse<List<VoucherResponse>> findByPeriod(@RequestParam Long periodId) {
        return ApiResponse.ok(voucherService.findByPeriod(periodId));
    }
}
