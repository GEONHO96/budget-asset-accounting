package com.arca.closing.web;

import com.arca.closing.dto.TrialBalanceSummaryResponse;
import com.arca.closing.service.ClosingService;
import com.arca.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 시산표 스냅샷 조회 API.
 */
@RestController
@RequestMapping("/api/trial-balances")
@RequiredArgsConstructor
public class TrialBalanceController {

    private final ClosingService closingService;

    /** 연·월 기준 시산표 스냅샷 목록 (계정 코드 오름차순). */
    @GetMapping
    public ApiResponse<TrialBalanceSummaryResponse> findByPeriod(
            @RequestParam int fiscalYear,
            @RequestParam int periodMonth) {
        return ApiResponse.ok(closingService.findSummary(fiscalYear, periodMonth));
    }
}
