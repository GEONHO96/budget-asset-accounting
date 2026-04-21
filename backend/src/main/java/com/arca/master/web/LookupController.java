package com.arca.master.web;

import com.arca.common.response.ApiResponse;
import com.arca.master.account.domain.Account;
import com.arca.master.account.domain.AccountStatus;
import com.arca.master.account.domain.AccountType;
import com.arca.master.account.repository.AccountRepository;
import com.arca.master.department.domain.Department;
import com.arca.master.department.domain.DepartmentStatus;
import com.arca.master.department.repository.DepartmentRepository;
import com.arca.master.vendor.domain.Vendor;
import com.arca.master.vendor.domain.VendorStatus;
import com.arca.master.vendor.repository.VendorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 마스터 데이터 간단 조회용 엔드포인트. 기안 화면 드롭다운 등에서 사용.
 */
@RestController
@RequestMapping("/api/lookups")
@RequiredArgsConstructor
public class LookupController {

    private final DepartmentRepository departmentRepository;
    private final AccountRepository accountRepository;
    private final VendorRepository vendorRepository;

    @GetMapping("/departments")
    public ApiResponse<List<LookupItem>> departments() {
        List<LookupItem> items = departmentRepository.findAll().stream()
                .filter(d -> d.getStatus() == DepartmentStatus.ACTIVE)
                .sorted((a, b) -> a.getCode().compareTo(b.getCode()))
                .map(LookupController::toItem)
                .toList();
        return ApiResponse.ok(items);
    }

    /**
     * 리프 계정 목록. {@code type=EXPENSE} 처럼 필터링 가능.
     * 지출결의 기안에서는 비용(EXPENSE) + 자산(ASSET) 선택하는 것이 일반적이라
     * 기본값은 전체 리프.
     */
    @GetMapping("/accounts")
    public ApiResponse<List<LookupItem>> accounts(
            @RequestParam(required = false) AccountType type,
            @RequestParam(required = false, defaultValue = "true") boolean leafOnly) {
        List<LookupItem> items = accountRepository.findAll().stream()
                .filter(a -> a.getStatus() == AccountStatus.ACTIVE)
                .filter(a -> !leafOnly || Boolean.TRUE.equals(a.getLeaf()))
                .filter(a -> type == null || a.getAccountType() == type)
                .sorted((a, b) -> a.getCode().compareTo(b.getCode()))
                .map(LookupController::toItem)
                .toList();
        return ApiResponse.ok(items);
    }

    @GetMapping("/vendors")
    public ApiResponse<List<LookupItem>> vendors() {
        List<LookupItem> items = vendorRepository.findAll().stream()
                .filter(v -> v.getStatus() == VendorStatus.ACTIVE)
                .sorted((a, b) -> a.getName().compareTo(b.getName()))
                .map(v -> new LookupItem(v.getId(), v.getBizNo(), v.getName()))
                .toList();
        return ApiResponse.ok(items);
    }

    public record LookupItem(Long id, String code, String name) {}

    private static LookupItem toItem(Department d) {
        return new LookupItem(d.getId(), d.getCode(), d.getName());
    }

    private static LookupItem toItem(Account a) {
        return new LookupItem(a.getId(), a.getCode(), a.getName());
    }
}
