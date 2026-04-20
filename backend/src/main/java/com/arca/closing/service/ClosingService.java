package com.arca.closing.service;

import com.arca.closing.domain.TrialBalanceSnapshot;
import com.arca.closing.dto.TrialBalanceSnapshotResponse;
import com.arca.closing.dto.TrialBalanceSummaryResponse;
import com.arca.closing.repository.TrialBalanceSnapshotRepository;
import com.arca.common.exception.BusinessException;
import com.arca.common.exception.ErrorCode;
import com.arca.master.account.domain.Account;
import com.arca.master.account.repository.AccountRepository;
import com.arca.master.department.domain.Department;
import com.arca.master.department.repository.DepartmentRepository;
import com.arca.master.period.domain.FiscalPeriod;
import com.arca.master.period.repository.FiscalPeriodRepository;
import com.arca.voucher.repository.VoucherLineRepository;
import com.arca.voucher.repository.VoucherLineRepository.BalanceSum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 월마감 서비스.
 *
 * <p>플로우:
 * <ol>
 *   <li>대상 기간이 OPEN 인지 확인 (이미 마감된 기간 재마감 방지)</li>
 *   <li>해당 기간의 POSTED 전표 라인을 (account, department) 별로 집계</li>
 *   <li>각 (account, department) 쌍에 대해 직전 기간 스냅샷의 closing 을 opening 으로 사용</li>
 *   <li>closing = opening + debitSum − creditSum (debit-positive 부호)</li>
 *   <li>TrialBalanceSnapshot row 저장</li>
 *   <li>FiscalPeriod.status = CLOSED 전이</li>
 * </ol>
 *
 * <p>회계의 불변조건: 모든 (account, dept) 의 debit_sum 합 = 모든 credit_sum 합.
 * {@link ClosingResult} 에서 이 총합을 리턴하여 호출자가 검증할 수 있게 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClosingService {

    private final FiscalPeriodRepository fiscalPeriodRepository;
    private final VoucherLineRepository voucherLineRepository;
    private final TrialBalanceSnapshotRepository snapshotRepository;
    private final AccountRepository accountRepository;
    private final DepartmentRepository departmentRepository;

    @Transactional
    public ClosingResult close(int fiscalYear, int periodMonth) {
        FiscalPeriod period = fiscalPeriodRepository
                .findByFiscalYearAndPeriodMonth(fiscalYear, periodMonth)
                .orElseThrow(() -> new BusinessException(ErrorCode.FISCAL_PERIOD_NOT_FOUND));

        if (!period.isOpen()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "이미 마감된 기간입니다: " + period.getStatus());
        }

        // (1) 집계
        List<BalanceSum> sums = voucherLineRepository.sumByAccountAndDepartmentForPeriod(period.getId());
        log.info("기간 마감 집계 완료: {}건 (year={}, month={})", sums.size(), fiscalYear, periodMonth);

        // account / department 미리 조회해 일괄 resolve
        Map<Long, Account> accountCache = new HashMap<>();
        Map<Long, Department> deptCache = new HashMap<>();

        long totalDebit = 0L;
        long totalCredit = 0L;
        List<TrialBalanceSnapshot> snapshots = new ArrayList<>(sums.size());
        LocalDateTime now = LocalDateTime.now();

        for (BalanceSum sum : sums) {
            Account account = accountCache.computeIfAbsent(sum.accountId(),
                    id -> accountRepository.findById(id)
                            .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND)));
            Department dept = sum.departmentId() == null ? null
                    : deptCache.computeIfAbsent(sum.departmentId(),
                            id -> departmentRepository.findById(id)
                                    .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND)));

            long opening = snapshotRepository
                    .findLatestBefore(account.getId(), sum.departmentId(), period.getId())
                    .map(TrialBalanceSnapshot::getClosingBalanceMinor)
                    .orElse(0L);
            long closing = opening + sum.debitSum() - sum.creditSum();

            snapshots.add(TrialBalanceSnapshot.builder()
                    .period(period)
                    .account(account)
                    .department(dept)
                    .openingBalanceMinor(opening)
                    .debitSumMinor(sum.debitSum())
                    .creditSumMinor(sum.creditSum())
                    .closingBalanceMinor(closing)
                    .generatedAt(now)
                    .build());

            totalDebit += sum.debitSum();
            totalCredit += sum.creditSum();
        }

        snapshotRepository.saveAll(snapshots);
        log.info("시산표 스냅샷 저장 완료: {}건, 차변 합계 {} / 대변 합계 {}",
                snapshots.size(), totalDebit, totalCredit);

        // (2) 시산표 일치 검증
        if (totalDebit != totalCredit) {
            throw new BusinessException(ErrorCode.VOUCHER_UNBALANCED,
                    "시산표 차변·대변 합계가 일치하지 않습니다. debit=%d, credit=%d, diff=%d"
                            .formatted(totalDebit, totalCredit, totalDebit - totalCredit));
        }

        // (3) 기간 상태 전이
        period.close();

        return new ClosingResult(
                period.getId(), fiscalYear, periodMonth,
                snapshots.size(), totalDebit, totalCredit);
    }

    /** 시산표 조회 — lazy association 을 세션 내에서 모두 DTO 로 변환. */
    @Transactional(readOnly = true)
    public TrialBalanceSummaryResponse findSummary(int fiscalYear, int periodMonth) {
        FiscalPeriod period = fiscalPeriodRepository
                .findByFiscalYearAndPeriodMonth(fiscalYear, periodMonth)
                .orElseThrow(() -> new BusinessException(ErrorCode.FISCAL_PERIOD_NOT_FOUND));

        List<TrialBalanceSnapshotResponse> snapshots = snapshotRepository
                .findByPeriodIdOrderByAccount_CodeAsc(period.getId())
                .stream()
                .map(TrialBalanceSnapshotResponse::from)
                .toList();

        return TrialBalanceSummaryResponse.of(
                period.getId(), fiscalYear, periodMonth, snapshots);
    }

    public record ClosingResult(
            Long periodId,
            int fiscalYear,
            int periodMonth,
            int snapshotCount,
            long totalDebit,
            long totalCredit) {

        public boolean isBalanced() {
            return totalDebit == totalCredit;
        }
    }

    /** null-safe equals 헬퍼. */
    @SuppressWarnings("unused")
    private static boolean eq(Long a, Long b) {
        return Objects.equals(a, b);
    }
}
