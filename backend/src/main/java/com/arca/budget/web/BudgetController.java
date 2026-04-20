package com.arca.budget.web;

import com.arca.budget.dto.BudgetCreateRequest;
import com.arca.budget.dto.BudgetResponse;
import com.arca.budget.service.BudgetService;
import com.arca.common.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/budgets")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;

    /** 예산 편성 (한 건). */
    @PostMapping
    public ApiResponse<BudgetResponse> create(@Valid @RequestBody BudgetCreateRequest req) {
        return ApiResponse.ok(budgetService.create(req));
    }

    /** 예산 단건 조회. */
    @GetMapping("/{id}")
    public ApiResponse<BudgetResponse> findOne(@PathVariable Long id) {
        return ApiResponse.ok(budgetService.findById(id));
    }

    /**
     * 예산 목록 조회. 조회 축은 둘 중 하나:
     * <ul>
     *     <li>{@code ?fiscalYear=2026&periodMonth=4} — 해당 연월 전체 부서·계정</li>
     *     <li>{@code ?fiscalYear=2026&departmentId=2} — 해당 연도 특정 부서 12개월치</li>
     * </ul>
     */
    @GetMapping
    public ApiResponse<List<BudgetResponse>> findList(
            @RequestParam Integer fiscalYear,
            @RequestParam(required = false) Integer periodMonth,
            @RequestParam(required = false) Long departmentId) {

        if (periodMonth != null) {
            return ApiResponse.ok(budgetService.findByYearAndMonth(fiscalYear, periodMonth));
        }
        if (departmentId != null) {
            return ApiResponse.ok(budgetService.findByYearAndDepartment(fiscalYear, departmentId));
        }
        throw new IllegalArgumentException("periodMonth 또는 departmentId 중 하나는 필수입니다.");
    }
}
