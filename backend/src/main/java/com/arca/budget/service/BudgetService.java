package com.arca.budget.service;

import com.arca.budget.domain.Budget;
import com.arca.budget.domain.BudgetStatus;
import com.arca.budget.dto.BudgetCreateRequest;
import com.arca.budget.dto.BudgetResponse;
import com.arca.budget.repository.BudgetRepository;
import com.arca.common.exception.BusinessException;
import com.arca.common.exception.ErrorCode;
import com.arca.master.account.domain.Account;
import com.arca.master.account.repository.AccountRepository;
import com.arca.master.department.domain.Department;
import com.arca.master.department.repository.DepartmentRepository;
import com.arca.master.period.repository.FiscalPeriodRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final DepartmentRepository departmentRepository;
    private final AccountRepository accountRepository;
    private final FiscalPeriodRepository fiscalPeriodRepository;

    @Transactional
    public BudgetResponse create(BudgetCreateRequest req) {
        // 회계기간 존재 + 락 해제 확인
        var period = fiscalPeriodRepository
                .findByFiscalYearAndPeriodMonth(req.fiscalYear(), req.periodMonth())
                .orElseThrow(() -> new BusinessException(ErrorCode.FISCAL_PERIOD_NOT_FOUND));
        if (period.isLocked()) {
            throw new BusinessException(ErrorCode.FISCAL_PERIOD_LOCKED);
        }

        Department department = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND));

        Account account = accountRepository.findById(req.accountId())
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND));

        // 리프 계정만 예산 배정 허용 (대/중분류에 편성하면 원장 조회가 모호해짐)
        if (Boolean.FALSE.equals(account.getLeaf())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "리프 계정만 예산 편성 대상이 될 수 있습니다: " + account.getCode());
        }

        // 동일 (년, 월, 부서, 계정) 중복 방지
        if (budgetRepository.existsByFiscalYearAndPeriodMonthAndDepartmentAndAccount(
                req.fiscalYear(), req.periodMonth(), department, account)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "이미 편성된 예산입니다.");
        }

        Budget budget = Budget.builder()
                .fiscalYear(req.fiscalYear())
                .periodMonth(req.periodMonth())
                .department(department)
                .account(account)
                .initialAmountMinor(req.initialAmountMinor())
                .status(BudgetStatus.CONFIRMED)
                .build();

        return BudgetResponse.from(budgetRepository.save(budget));
    }

    public BudgetResponse findById(Long id) {
        return budgetRepository.findById(id)
                .map(BudgetResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.BUDGET_NOT_FOUND));
    }

    public List<BudgetResponse> findByYearAndMonth(Integer fiscalYear, Integer periodMonth) {
        return budgetRepository.findByFiscalYearAndPeriodMonth(fiscalYear, periodMonth)
                .stream().map(BudgetResponse::from).toList();
    }

    public List<BudgetResponse> findByYearAndDepartment(Integer fiscalYear, Long departmentId) {
        return budgetRepository.findByFiscalYearAndDepartmentId(fiscalYear, departmentId)
                .stream().map(BudgetResponse::from).toList();
    }
}
