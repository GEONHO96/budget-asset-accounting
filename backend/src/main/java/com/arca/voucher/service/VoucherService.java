package com.arca.voucher.service;

import com.arca.budget.domain.Budget;
import com.arca.budget.repository.BudgetRepository;
import com.arca.common.exception.BusinessException;
import com.arca.common.exception.ErrorCode;
import com.arca.expenditure.domain.Expenditure;
import com.arca.expenditure.domain.ExpenditureLine;
import com.arca.expenditure.domain.ExpenditureStatus;
import com.arca.expenditure.repository.ExpenditureRepository;
import com.arca.master.account.domain.Account;
import com.arca.master.account.repository.AccountRepository;
import com.arca.master.department.domain.Department;
import com.arca.master.department.repository.DepartmentRepository;
import com.arca.master.period.domain.FiscalPeriod;
import com.arca.master.period.repository.FiscalPeriodRepository;
import com.arca.master.user.domain.User;
import com.arca.master.user.repository.UserRepository;
import com.arca.voucher.domain.Voucher;
import com.arca.voucher.domain.VoucherLine;
import com.arca.voucher.domain.VoucherSourceType;
import com.arca.voucher.dto.VoucherCreateRequest;
import com.arca.voucher.dto.VoucherLineRequest;
import com.arca.voucher.dto.VoucherResponse;
import com.arca.voucher.repository.VoucherRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VoucherService {

    private final VoucherRepository voucherRepository;
    private final ExpenditureRepository expenditureRepository;
    private final BudgetRepository budgetRepository;
    private final AccountRepository accountRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final FiscalPeriodRepository fiscalPeriodRepository;

    /**
     * 지출결의서 전기 시 대변에 들어가는 기본 지급 계정 (보통예금).
     * 실무에선 지급 형태(즉시/미지급)에 따라 분기해야 하나, M5에선 단순화.
     */
    private static final String DEFAULT_PAYMENT_ACCOUNT_CODE = "110200";

    // -------------------------------------------------------------------------
    // 1) 지출결의서 전기 — APPROVED Expenditure → POSTED Voucher + 예산 execute
    // -------------------------------------------------------------------------

    @Transactional
    public VoucherResponse postExpenditure(Long expenditureId, Long postedById) {
        Expenditure e = expenditureRepository.findById(expenditureId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EXPENDITURE_NOT_FOUND));

        if (e.getStatus() != ExpenditureStatus.APPROVED) {
            throw new BusinessException(ErrorCode.EXPENDITURE_INVALID_STATUS,
                    "APPROVED 상태에서만 전기 가능합니다. 현재: " + e.getStatus());
        }

        User poster = userRepository.findById(postedById)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        LocalDate budgetDate = e.effectiveBudgetDate();
        FiscalPeriod period = loadPeriodOrThrow(budgetDate);
        if (period.isLocked()) {
            throw new BusinessException(ErrorCode.FISCAL_PERIOD_LOCKED);
        }

        Account paymentAccount = accountRepository.findByCode(DEFAULT_PAYMENT_ACCOUNT_CODE)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND,
                        "기본 지급 계정(%s)을 찾을 수 없습니다.".formatted(DEFAULT_PAYMENT_ACCOUNT_CODE)));

        // 차변 라인들(결의서 라인 = 비용 계정) + 대변 라인 1개(지급 계정, 총액)
        List<VoucherLine> lines = new ArrayList<>();
        int lineNo = 1;
        long totalAmount = 0L;
        for (ExpenditureLine el : e.getLines()) {
            lines.add(VoucherLine.builder()
                    .lineNo(lineNo++)
                    .account(el.getAccount())
                    .department(el.effectiveDepartment())
                    .debitMinor(el.getAmountMinor())
                    .creditMinor(0L)
                    .description(el.getDescription())
                    .build());
            totalAmount += el.getAmountMinor();
        }
        lines.add(VoucherLine.builder()
                .lineNo(lineNo)
                .account(paymentAccount)
                .department(e.getDepartment())
                .debitMinor(0L)
                .creditMinor(totalAmount)
                .description(e.getDocNo() + " 지급")
                .build());

        Voucher voucher = Voucher.draft(
                "VCH-TBD-" + System.nanoTime(),
                period,
                budgetDate,
                VoucherSourceType.EXPENDITURE,
                e.getId(),
                e.getTitle(),
                lines);

        // 예산 committed → executed 이동 (라인별)
        for (ExpenditureLine el : e.getLines()) {
            Budget budget = budgetRepository
                    .findByFiscalYearAndPeriodMonthAndDepartmentAndAccount(
                            budgetDate.getYear(), budgetDate.getMonthValue(),
                            el.effectiveDepartment(), el.getAccount())
                    .orElseThrow(() -> new BusinessException(ErrorCode.BUDGET_NOT_FOUND));
            try {
                budget.execute(el.getAmountMinor());
            } catch (IllegalArgumentException ex) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, ex.getMessage());
            }
        }

        voucher.post(poster);
        Voucher saved = voucherRepository.saveAndFlush(voucher);
        saved.assignVoucherNo(buildVoucherNo(budgetDate, saved.getId()));

        // 지출결의서에 전기 완료 마킹
        e.markExecuted(saved.getId());

        return VoucherResponse.from(saved);
    }

    // -------------------------------------------------------------------------
    // 2) 수기 전표 생성 (source_type = MANUAL)
    // -------------------------------------------------------------------------

    @Transactional
    public VoucherResponse createManual(VoucherCreateRequest req) {
        User poster = userRepository.findById(req.postedById())
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        FiscalPeriod period = loadPeriodOrThrow(req.voucherDate());
        if (period.isLocked()) {
            throw new BusinessException(ErrorCode.FISCAL_PERIOD_LOCKED);
        }

        List<VoucherLine> lines = new ArrayList<>();
        int lineNo = 1;
        for (VoucherLineRequest lr : req.lines()) {
            Account account = accountRepository.findById(lr.accountId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND));
            if (Boolean.FALSE.equals(account.getLeaf())) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST,
                        "리프 계정만 전표 입력 가능합니다: " + account.getCode());
            }
            Department dept = (lr.departmentId() != null)
                    ? departmentRepository.findById(lr.departmentId())
                            .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND))
                    : null;
            try {
                lines.add(VoucherLine.builder()
                        .lineNo(lineNo++)
                        .account(account)
                        .department(dept)
                        .debitMinor(lr.debitMinor())
                        .creditMinor(lr.creditMinor())
                        .description(lr.description())
                        .build());
            } catch (IllegalArgumentException ex) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, ex.getMessage());
            }
        }

        Voucher voucher;
        try {
            voucher = Voucher.draft(
                    "VCH-TBD-" + System.nanoTime(),
                    period, req.voucherDate(),
                    VoucherSourceType.MANUAL, null,
                    req.description(), lines);
        } catch (IllegalStateException ex) {
            throw new BusinessException(ErrorCode.VOUCHER_UNBALANCED, ex.getMessage());
        }

        voucher.post(poster);
        Voucher saved = voucherRepository.saveAndFlush(voucher);
        saved.assignVoucherNo(buildVoucherNo(req.voucherDate(), saved.getId()));
        return VoucherResponse.from(saved);
    }

    // -------------------------------------------------------------------------
    // 3) 역분개
    // -------------------------------------------------------------------------

    @Transactional
    public VoucherResponse reverse(Long voucherId, Long postedById, String reason) {
        Voucher original = voucherRepository.findById(voucherId)
                .orElseThrow(() -> new BusinessException(ErrorCode.VOUCHER_NOT_FOUND));

        if (original.getStatus() != com.arca.voucher.domain.VoucherStatus.POSTED) {
            throw new BusinessException(ErrorCode.VOUCHER_ALREADY_POSTED,
                    "POSTED 전표만 역분개할 수 있습니다. 현재: " + original.getStatus());
        }

        User poster = userRepository.findById(postedById)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        FiscalPeriod period = original.getPeriod();
        if (period.isLocked()) {
            throw new BusinessException(ErrorCode.FISCAL_PERIOD_LOCKED);
        }

        // 차·대변 뒤집은 라인 복제
        List<VoucherLine> reverseLines = new ArrayList<>();
        int lineNo = 1;
        for (VoucherLine ol : original.getLines()) {
            reverseLines.add(VoucherLine.builder()
                    .lineNo(lineNo++)
                    .account(ol.getAccount())
                    .department(ol.getDepartment())
                    .debitMinor(ol.getCreditMinor())   // 뒤집기
                    .creditMinor(ol.getDebitMinor())
                    .description("역분개: " + ol.getDescription())
                    .build());
        }

        String description = "역분개 (원본: %s)%s".formatted(
                original.getVoucherNo(),
                (reason != null && !reason.isBlank()) ? " — " + reason : "");

        Voucher counter = Voucher.draft(
                "VCH-TBD-" + System.nanoTime(),
                period, LocalDate.now(),
                original.getSourceType(), original.getSourceId(),
                description, reverseLines);
        counter.markAsReversalOf(original.getId());
        counter.post(poster);

        Voucher savedCounter = voucherRepository.saveAndFlush(counter);
        savedCounter.assignVoucherNo(buildVoucherNo(savedCounter.getVoucherDate(), savedCounter.getId()));

        // 원본을 REVERSED로 마킹 + 역분개 전표 id 링크
        original.markReversedBy(savedCounter);

        // 원본이 지출결의서 전기였으면 예산 executed 해제
        if (original.getSourceType() == VoucherSourceType.EXPENDITURE && original.getSourceId() != null) {
            restoreExpenditureBudget(original);
        }

        return VoucherResponse.from(savedCounter);
    }

    private void restoreExpenditureBudget(Voucher originalVoucher) {
        Expenditure e = expenditureRepository.findById(originalVoucher.getSourceId())
                .orElseThrow(() -> new BusinessException(ErrorCode.EXPENDITURE_NOT_FOUND));
        LocalDate date = e.effectiveBudgetDate();
        for (ExpenditureLine el : e.getLines()) {
            Budget budget = budgetRepository
                    .findByFiscalYearAndPeriodMonthAndDepartmentAndAccount(
                            date.getYear(), date.getMonthValue(),
                            el.effectiveDepartment(), el.getAccount())
                    .orElseThrow(() -> new BusinessException(ErrorCode.BUDGET_NOT_FOUND));
            budget.reverseExecute(el.getAmountMinor());
        }
    }

    // -------------------------------------------------------------------------
    // 조회
    // -------------------------------------------------------------------------

    public VoucherResponse findById(Long id) {
        return VoucherResponse.from(voucherRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.VOUCHER_NOT_FOUND)));
    }

    public List<VoucherResponse> findByPeriod(Long periodId) {
        return voucherRepository.findByPeriodIdOrderByVoucherDateDesc(periodId)
                .stream().map(VoucherResponse::from).toList();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private FiscalPeriod loadPeriodOrThrow(LocalDate date) {
        return fiscalPeriodRepository
                .findByFiscalYearAndPeriodMonth(date.getYear(), date.getMonthValue())
                .orElseThrow(() -> new BusinessException(ErrorCode.FISCAL_PERIOD_NOT_FOUND));
    }

    private String buildVoucherNo(LocalDate date, Long id) {
        return "VCH-%04d%02d-%07d".formatted(date.getYear(), date.getMonthValue(), id);
    }
}
