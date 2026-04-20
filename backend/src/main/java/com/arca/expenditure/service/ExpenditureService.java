package com.arca.expenditure.service;

import com.arca.budget.domain.Budget;
import com.arca.budget.repository.BudgetRepository;
import com.arca.common.exception.BusinessException;
import com.arca.common.exception.ErrorCode;
import com.arca.expenditure.domain.*;
import com.arca.expenditure.dto.ApprovalRequest;
import com.arca.expenditure.dto.ExpenditureCreateRequest;
import com.arca.expenditure.dto.ExpenditureLineRequest;
import com.arca.expenditure.dto.ExpenditureResponse;
import com.arca.expenditure.repository.ExpenditureApprovalRepository;
import com.arca.expenditure.repository.ExpenditureRepository;
import com.arca.master.account.domain.Account;
import com.arca.master.account.repository.AccountRepository;
import com.arca.master.department.domain.Department;
import com.arca.master.department.repository.DepartmentRepository;
import com.arca.master.period.domain.FiscalPeriod;
import com.arca.master.period.repository.FiscalPeriodRepository;
import com.arca.master.user.domain.User;
import com.arca.master.user.domain.UserRole;
import com.arca.master.user.repository.UserRepository;
import com.arca.master.vendor.domain.Vendor;
import com.arca.master.vendor.repository.VendorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 지출결의서 유즈케이스. 상태 전이는 엔티티가, 교차 도메인(예산 차감) 조율은 여기서.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExpenditureService {

    private final ExpenditureRepository expenditureRepository;
    private final ExpenditureApprovalRepository approvalRepository;
    private final BudgetRepository budgetRepository;
    private final AccountRepository accountRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final VendorRepository vendorRepository;
    private final FiscalPeriodRepository fiscalPeriodRepository;

    private static final Set<UserRole> APPROVE_ALLOWED_ROLES =
            Set.of(UserRole.APPROVER, UserRole.ACCOUNTANT, UserRole.ADMIN);

    // -------------------------------------------------------------------------
    // Create (DRAFT)
    // -------------------------------------------------------------------------

    @Transactional
    public ExpenditureResponse create(ExpenditureCreateRequest req) {
        if (req.lines() == null || req.lines().isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "최소 1개 이상의 라인이 필요합니다.");
        }

        Department headerDept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND));

        User drafter = userRepository.findById(req.drafterId())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        Vendor vendor = null;
        if (req.vendorId() != null) {
            vendor = vendorRepository.findById(req.vendorId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REQUEST,
                            "존재하지 않는 거래처입니다."));
        }

        // 회계기간 락 확인 (예산 차감 시점 기준 기간)
        LocalDate periodDate = req.paymentDueDate() != null ? req.paymentDueDate() : LocalDate.now();
        ensurePeriodNotLocked(periodDate);

        // 라인 조립
        List<ExpenditureLine> lines = new ArrayList<>();
        int lineNo = 1;
        for (ExpenditureLineRequest lr : req.lines()) {
            Account account = accountRepository.findById(lr.accountId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND));
            if (Boolean.FALSE.equals(account.getLeaf())) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST,
                        "리프 계정만 지정 가능합니다: " + account.getCode());
            }
            Department lineDept = (lr.departmentId() != null)
                    ? departmentRepository.findById(lr.departmentId())
                        .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND))
                    : null;

            lines.add(ExpenditureLine.builder()
                    .lineNo(lineNo++)
                    .account(account)
                    .department(lineDept)
                    .amountMinor(lr.amountMinor())
                    .description(lr.description())
                    .build());
        }

        // 1) 임시 docNo로 저장하여 id 확보 (IDENTITY 전략 — insert 발생)
        String tempDocNo = "EXP-TBD-" + System.nanoTime();
        Expenditure draft = Expenditure.draft(tempDocNo, req.title(), headerDept, drafter, vendor,
                req.paymentDueDate(), lines);
        Expenditure saved = expenditureRepository.saveAndFlush(draft);

        // 2) id 기반 최종 docNo 할당 — dirty checking으로 커밋 시 UPDATE. race-free.
        String finalDocNo = "EXP-%04d-%07d".formatted(periodDate.getYear(), saved.getId());
        saved.assignDocNo(finalDocNo);

        return ExpenditureResponse.from(saved);
    }

    // -------------------------------------------------------------------------
    // Submit (DRAFT → PENDING) — 예산 존재 확인만. 차감은 승인 시점.
    // -------------------------------------------------------------------------

    @Transactional
    public ExpenditureResponse submit(Long expenditureId) {
        Expenditure e = loadOrThrow(expenditureId);
        ensurePeriodNotLocked(e.effectiveBudgetDate());

        // 각 라인별 예산 존재 확인 (잔액은 승인 시 다시 본다)
        LocalDate budgetDate = e.effectiveBudgetDate();
        for (ExpenditureLine line : e.getLines()) {
            resolveBudget(budgetDate, line.effectiveDepartment(), line.getAccount());
        }

        e.submit();
        return ExpenditureResponse.from(e);
    }

    // -------------------------------------------------------------------------
    // Approve (PENDING → APPROVED) — 예산 committed 선점
    // -------------------------------------------------------------------------

    @Transactional
    public ExpenditureResponse approve(Long expenditureId, ApprovalRequest req) {
        Expenditure e = loadOrThrow(expenditureId);
        User approver = loadApprover(req.approverId());

        LocalDate budgetDate = e.effectiveBudgetDate();
        ensurePeriodNotLocked(budgetDate);

        // 상태 전이 먼저 (예외 빨리)
        e.approve();

        // 예산 선점
        for (ExpenditureLine line : e.getLines()) {
            Budget budget = resolveBudget(budgetDate, line.effectiveDepartment(), line.getAccount());
            try {
                budget.commit(line.getAmountMinor());
            } catch (IllegalArgumentException ex) {
                throw new BusinessException(ErrorCode.BUDGET_EXCEEDED, ex.getMessage());
            } catch (IllegalStateException ex) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, ex.getMessage());
            }
        }

        // 결재 이력 append
        appendApproval(e, approver, ApprovalAction.APPROVE, req.comment());
        return ExpenditureResponse.from(e);
    }

    // -------------------------------------------------------------------------
    // Reject (PENDING → REJECTED) — 선점 없었으므로 복원 불필요
    // -------------------------------------------------------------------------

    @Transactional
    public ExpenditureResponse reject(Long expenditureId, ApprovalRequest req) {
        Expenditure e = loadOrThrow(expenditureId);
        User approver = loadApprover(req.approverId());

        e.reject();
        appendApproval(e, approver, ApprovalAction.REJECT, req.comment());
        return ExpenditureResponse.from(e);
    }

    // -------------------------------------------------------------------------
    // Cancel — APPROVED에서 온 경우 committed 복원
    // -------------------------------------------------------------------------

    @Transactional
    public ExpenditureResponse cancel(Long expenditureId) {
        Expenditure e = loadOrThrow(expenditureId);

        boolean needRelease = e.hasBudgetCommit();
        e.cancel();

        if (needRelease) {
            LocalDate budgetDate = e.effectiveBudgetDate();
            for (ExpenditureLine line : e.getLines()) {
                Budget budget = resolveBudget(budgetDate, line.effectiveDepartment(), line.getAccount());
                budget.releaseCommit(line.getAmountMinor());
            }
        }
        return ExpenditureResponse.from(e);
    }

    // -------------------------------------------------------------------------
    // Queries
    // -------------------------------------------------------------------------

    public ExpenditureResponse findById(Long id) {
        return ExpenditureResponse.from(loadOrThrow(id));
    }

    public List<ExpenditureResponse> findByDrafter(Long drafterId, ExpenditureStatus status) {
        var list = (status != null)
                ? expenditureRepository.findByDrafterIdAndStatusOrderBySubmittedAtDesc(drafterId, status)
                : expenditureRepository.findByDrafterIdOrderBySubmittedAtDesc(drafterId);
        return list.stream().map(ExpenditureResponse::from).toList();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Expenditure loadOrThrow(Long id) {
        return expenditureRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.EXPENDITURE_NOT_FOUND));
    }

    private User loadApprover(Long approverId) {
        User user = userRepository.findById(approverId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        if (!APPROVE_ALLOWED_ROLES.contains(user.getRole())) {
            throw new BusinessException(ErrorCode.FORBIDDEN,
                    "결재 권한이 없는 사용자입니다: " + user.getRole());
        }
        return user;
    }

    private Budget resolveBudget(LocalDate date, Department dept, Account account) {
        return budgetRepository
                .findByFiscalYearAndPeriodMonthAndDepartmentAndAccount(
                        date.getYear(), date.getMonthValue(), dept, account)
                .orElseThrow(() -> new BusinessException(ErrorCode.BUDGET_NOT_FOUND,
                        "예산이 편성되지 않은 (부서=%s, 계정=%s, %d-%02d)".formatted(
                                dept.getCode(), account.getCode(),
                                date.getYear(), date.getMonthValue())));
    }

    private FiscalPeriod ensurePeriodNotLocked(LocalDate date) {
        FiscalPeriod period = fiscalPeriodRepository
                .findByFiscalYearAndPeriodMonth(date.getYear(), date.getMonthValue())
                .orElseThrow(() -> new BusinessException(ErrorCode.FISCAL_PERIOD_NOT_FOUND));
        if (period.isLocked()) {
            throw new BusinessException(ErrorCode.FISCAL_PERIOD_LOCKED);
        }
        return period;
    }

    private void appendApproval(Expenditure e, User approver, ApprovalAction action, String comment) {
        long existing = approvalRepository.countByExpenditureId(e.getId());
        ExpenditureApproval approval = ExpenditureApproval.builder()
                .expenditure(e)
                .approver(approver)
                .orderNo((int) (existing + 1))
                .action(action)
                .comment(comment)
                .actedAt(LocalDateTime.now())
                .build();
        approvalRepository.save(approval);
    }
}
