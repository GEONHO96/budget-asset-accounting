package com.arca.closing.service;

import com.arca.closing.repository.TrialBalanceSnapshotRepository;
import com.arca.closing.repository.TrialBalanceSnapshotRepository.AccountTypeSum;
import com.arca.common.exception.BusinessException;
import com.arca.common.exception.ErrorCode;
import com.arca.master.account.domain.Account;
import com.arca.master.account.domain.AccountType;
import com.arca.master.account.repository.AccountRepository;
import com.arca.master.period.domain.FiscalPeriod;
import com.arca.master.period.domain.PeriodStatus;
import com.arca.master.period.repository.FiscalPeriodRepository;
import com.arca.master.user.domain.User;
import com.arca.master.user.repository.UserRepository;
import com.arca.voucher.domain.Voucher;
import com.arca.voucher.domain.VoucherLine;
import com.arca.voucher.domain.VoucherSourceType;
import com.arca.voucher.repository.VoucherRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 연결산 (Year-end closing).
 *
 * <p>회계적 의미:
 * <ol>
 *   <li>수익(REVENUE)·비용(EXPENSE) 계정의 기말 잔액을 상쇄(close-out)</li>
 *   <li>차액 = 당기순손익 을 이익잉여금(320000)으로 대체</li>
 *   <li>해당 연도 모든 월을 LOCKED 로 전이 — 이후 수정 불가</li>
 * </ol>
 *
 * <p>간소화 범위:
 * <ul>
 *   <li>이익잉여금 계정 1개로 단순화 (미처분·처분 구분 없음)</li>
 *   <li>결산 전표는 연 12월 말일자로 1건만 생성</li>
 *   <li>부서별 분개는 하지 않음 (연결산은 전사 관점)</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class YearClosingService {

    /** V5 에서 시드된 이익잉여금 계정 코드. */
    public static final String RETAINED_EARNINGS_CODE = "320000";

    private final FiscalPeriodRepository fiscalPeriodRepository;
    private final TrialBalanceSnapshotRepository snapshotRepository;
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final VoucherRepository voucherRepository;

    @Transactional
    public YearClosingResult closeYear(int fiscalYear, Long postedById) {
        // (1) 모든 월이 CLOSED 여야 함 (OPEN 이 남아 있으면 수치 미확정)
        List<FiscalPeriod> periods = fiscalPeriodRepository
                .findByFiscalYearOrderByPeriodMonthAsc(fiscalYear);
        if (periods.size() != 12) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "해당 연도의 12개월 회계기간이 모두 존재하지 않습니다: %d개".formatted(periods.size()));
        }

        List<Integer> notClosed = periods.stream()
                .filter(p -> p.getStatus() != PeriodStatus.CLOSED)
                .map(FiscalPeriod::getPeriodMonth)
                .toList();
        if (!notClosed.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "모든 월이 마감(CLOSED) 상태여야 합니다. 미마감 월: " + notClosed);
        }

        // (2) 연간 수익·비용 집계 → 당기순손익 계산
        //     REVENUE (대변 정상): 잔액 = credit − debit → 플러스면 수익
        //     EXPENSE (차변 정상): 잔액 = debit − credit → 플러스면 비용
        List<AccountTypeSum> revenues = snapshotRepository
                .sumByAccountForYearAndType(fiscalYear, AccountType.REVENUE);
        List<AccountTypeSum> expenses = snapshotRepository
                .sumByAccountForYearAndType(fiscalYear, AccountType.EXPENSE);

        long totalRevenue = revenues.stream().mapToLong(s -> s.creditSum() - s.debitSum()).sum();
        long totalExpense = expenses.stream().mapToLong(s -> s.debitSum() - s.creditSum()).sum();
        long netIncome = totalRevenue - totalExpense;

        log.info("연결산 {}: 총수익={}, 총비용={}, 당기순손익={}",
                fiscalYear, totalRevenue, totalExpense, netIncome);

        // (3) 결산 전표 생성 (12월 말일자)
        //     수익을 차변으로 상쇄 + 비용을 대변으로 상쇄 + 차액을 이익잉여금으로 대체
        FiscalPeriod december = periods.get(11);
        Voucher voucher = buildClosingVoucher(
                fiscalYear, december, revenues, expenses, netIncome, postedById);
        Voucher savedVoucher = voucherRepository.saveAndFlush(voucher);
        savedVoucher.assignVoucherNo("VCH-%04d12-%07d".formatted(fiscalYear, savedVoucher.getId()));

        // (4) 모든 월을 LOCKED 로 전이
        //     결산 전표는 12월 기간이 CLOSED 상태에서 생성되어야 하므로 lock 은 마지막에.
        //     Voucher.post() 가 OPEN 만 허용하므로, 결산 전표 생성을 위해 12월만
        //     임시로 OPEN 처리한 뒤 전기 → 즉시 LOCKED 로 전이하는 방식은 복잡.
        //     대신 결산 전표는 SYSTEM 이 CLOSED 기간에 직접 저장하도록
        //     Voucher.postForClosing() 을 엔티티에 추가 (아래 5번 참고).
        for (FiscalPeriod p : periods) {
            p.lock();
        }

        return new YearClosingResult(
                fiscalYear,
                savedVoucher.getId(),
                totalRevenue,
                totalExpense,
                netIncome,
                periods.size());
    }

    private Voucher buildClosingVoucher(int fiscalYear, FiscalPeriod december,
                                         List<AccountTypeSum> revenues,
                                         List<AccountTypeSum> expenses,
                                         long netIncome, Long postedById) {
        User poster = userRepository.findById(postedById)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        Account retainedEarnings = accountRepository.findByCode(RETAINED_EARNINGS_CODE)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOUNT_NOT_FOUND,
                        "이익잉여금 계정(%s)을 찾을 수 없습니다.".formatted(RETAINED_EARNINGS_CODE)));

        List<VoucherLine> lines = new ArrayList<>();
        int lineNo = 1;

        // 수익 계정들을 차변으로 상쇄 (각 계정의 잔액 = credit - debit > 0 인 경우만)
        for (AccountTypeSum s : revenues) {
            long balance = s.creditSum() - s.debitSum();
            if (balance <= 0) continue;
            Account account = accountRepository.findById(s.accountId()).orElseThrow();
            lines.add(VoucherLine.builder()
                    .lineNo(lineNo++).account(account)
                    .debitMinor(balance).creditMinor(0L)
                    .description("연결산 수익 대체").build());
        }
        // 비용 계정들을 대변으로 상쇄
        for (AccountTypeSum s : expenses) {
            long balance = s.debitSum() - s.creditSum();
            if (balance <= 0) continue;
            Account account = accountRepository.findById(s.accountId()).orElseThrow();
            lines.add(VoucherLine.builder()
                    .lineNo(lineNo++).account(account)
                    .debitMinor(0L).creditMinor(balance)
                    .description("연결산 비용 대체").build());
        }
        // 당기순손익을 이익잉여금으로 대체
        //   netIncome > 0 (이익) → 이익잉여금 대변 증가
        //   netIncome < 0 (손실) → 이익잉여금 차변 감소
        //   netIncome = 0 → 라인 불필요하지만 그 경우 전체 라인이 0 개면 빈 전표라 거부됨
        if (netIncome > 0) {
            lines.add(VoucherLine.builder()
                    .lineNo(lineNo).account(retainedEarnings)
                    .debitMinor(0L).creditMinor(netIncome)
                    .description("당기순이익 이월").build());
        } else if (netIncome < 0) {
            lines.add(VoucherLine.builder()
                    .lineNo(lineNo).account(retainedEarnings)
                    .debitMinor(-netIncome).creditMinor(0L)
                    .description("당기순손실 이월").build());
        }

        if (lines.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "연결산 대상 수익·비용 잔액이 없습니다.");
        }

        LocalDate voucherDate = december.getEndDate();
        Voucher voucher;
        try {
            voucher = Voucher.draft(
                    "VCH-TBD-" + System.nanoTime(),
                    december, voucherDate,
                    VoucherSourceType.CLOSING, (long) fiscalYear,
                    "연결산 %d".formatted(fiscalYear),
                    lines);
        } catch (IllegalStateException ex) {
            throw new BusinessException(ErrorCode.VOUCHER_UNBALANCED, ex.getMessage());
        }
        // 12월 기간이 CLOSED 상태라 post() 는 OPEN 체크에서 거부. 직접 전기.
        voucher.postAsClosing(poster);
        return voucher;
    }

    public record YearClosingResult(
            int fiscalYear,
            Long closingVoucherId,
            long totalRevenue,
            long totalExpense,
            long netIncome,
            int lockedPeriodCount) {
    }
}
