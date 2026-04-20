package com.arca.closing.batch;

import com.arca.closing.service.ClosingService;
import com.arca.master.period.domain.PeriodStatus;
import com.arca.master.period.repository.FiscalPeriodRepository;
import com.arca.voucher.domain.Voucher;
import com.arca.voucher.domain.VoucherSourceType;
import com.arca.voucher.dto.VoucherCreateRequest;
import com.arca.voucher.dto.VoucherLineRequest;
import com.arca.voucher.repository.VoucherRepository;
import com.arca.voucher.service.VoucherService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.test.JobLauncherTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 연결산 Job 통합 테스트.
 *
 * <p>시나리오: 2027년(아직 테스트 오염이 없는 연도) 12개월을 모두 마감한 뒤 연결산 실행.
 * 해당 연도는 V2 시드에 없으므로 테스트 내부에서 직접 회계기간을 12개 생성한다.
 */
@SpringBootTest
@SpringBatchTest
@DisplayName("Spring Batch 연결산 Job")
class YearClosingJobTest {

    private static final int TARGET_YEAR = 2027;
    private static final Long ACCOUNT_TRAVEL = 19L;  // 여비교통비 (비용)
    private static final Long ACCOUNT_REVENUE = 16L; // 영업수익
    private static final Long ACCOUNT_BANK = 4L;     // 보통예금
    private static final Long USER_APPROVER = 2L;
    private static final Long DEPT_FIN = 2L;

    @Autowired private JobLauncherTestUtils jobLauncherTestUtils;
    @Autowired private FiscalPeriodRepository fiscalPeriodRepository;
    @Autowired private VoucherRepository voucherRepository;
    @Autowired private VoucherService voucherService;
    @Autowired private ClosingService closingService;
    @Autowired private org.springframework.batch.core.Job yearClosingJob;
    @Autowired private org.springframework.batch.core.Job monthlyClosingJob;

    @BeforeEach
    void setUpJob() {
        jobLauncherTestUtils.setJob(yearClosingJob);
    }

    /** 2027년 12개월 기간을 씨드 (V2 는 2026년만 있음). */
    private void seed2027Periods() {
        if (!fiscalPeriodRepository.findByFiscalYearOrderByPeriodMonthAsc(TARGET_YEAR).isEmpty()) {
            return; // 이미 있음
        }
        for (int m = 1; m <= 12; m++) {
            YearMonth ym = new YearMonth(TARGET_YEAR, m);
            fiscalPeriodRepository.save(com.arca.master.period.domain.FiscalPeriod.builder()
                    .fiscalYear(TARGET_YEAR)
                    .periodMonth(m)
                    .startDate(LocalDate.of(TARGET_YEAR, m, 1))
                    .endDate(ym.lastDay())
                    .status(PeriodStatus.OPEN)
                    .build());
        }
    }

    private void closeMonth(int year, int month) throws Exception {
        jobLauncherTestUtils.setJob(monthlyClosingJob);
        jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addLong("fiscalYear", (long) year)
                .addLong("periodMonth", (long) month)
                .addLong("runId", System.currentTimeMillis())
                .toJobParameters());
        jobLauncherTestUtils.setJob(yearClosingJob);
    }

    @Test
    @DisplayName("연결산 happy-path — 12개월 모두 CLOSED → 결산 전표 생성, 모든 기간 LOCKED, 당기순손익 산출")
    void closeYear_ok() throws Exception {
        seed2027Periods();

        // 3월에 수익 전표 1건 (영업수익 500,000)
        voucherService.createManual(new VoucherCreateRequest(
                LocalDate.of(TARGET_YEAR, 3, 15), "영업 수익",
                List.of(
                        new VoucherLineRequest(ACCOUNT_BANK, DEPT_FIN, 500_000L, 0L, "입금"),
                        new VoucherLineRequest(ACCOUNT_REVENUE, DEPT_FIN, 0L, 500_000L, "매출")),
                USER_APPROVER));

        // 7월에 비용 전표 1건 (여비교통비 200,000)
        voucherService.createManual(new VoucherCreateRequest(
                LocalDate.of(TARGET_YEAR, 7, 10), "출장",
                List.of(
                        new VoucherLineRequest(ACCOUNT_TRAVEL, DEPT_FIN, 200_000L, 0L, "KTX"),
                        new VoucherLineRequest(ACCOUNT_BANK, DEPT_FIN, 0L, 200_000L, "지급")),
                USER_APPROVER));

        // 1~12월 월마감
        for (int m = 1; m <= 12; m++) closeMonth(TARGET_YEAR, m);

        // 연결산 실행
        JobExecution exec = jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addLong("fiscalYear", (long) TARGET_YEAR)
                .addLong("runId", System.currentTimeMillis())
                .toJobParameters());

        assertThat(exec.getExitStatus()).isEqualTo(ExitStatus.COMPLETED);

        // 모든 기간 LOCKED 확인
        var periods = fiscalPeriodRepository.findByFiscalYearOrderByPeriodMonthAsc(TARGET_YEAR);
        assertThat(periods).hasSize(12);
        assertThat(periods).allSatisfy(p ->
                assertThat(p.getStatus()).isEqualTo(PeriodStatus.LOCKED));

        // 결산 전표 1건 생성 확인 (source_type=CLOSING)
        var closingVouchers = voucherRepository.findBySourceTypeAndSourceId(
                VoucherSourceType.CLOSING, (long) TARGET_YEAR);
        assertThat(closingVouchers).hasSize(1);
        Voucher cv = closingVouchers.get(0);
        assertThat(cv.getStatus().name()).isEqualTo("POSTED");
        // 수익 500,000 − 비용 200,000 = 순이익 300,000
        // 분개: 차변 영업수익 500,000 + 대변 여비교통비 200,000 + 대변 이익잉여금 300,000
        // 차변 합 = 500,000, 대변 합 = 500,000 → 균형
        assertThat(cv.getTotalDebitMinor()).isEqualTo(500_000L);
        assertThat(cv.getTotalCreditMinor()).isEqualTo(500_000L);

        // execution context 에 결과 전파
        var ctx = exec.getExecutionContext();
        assertThat(ctx.getLong("yearClose.netIncome")).isEqualTo(300_000L);
        assertThat(ctx.getLong("yearClose.totalRevenue")).isEqualTo(500_000L);
        assertThat(ctx.getLong("yearClose.totalExpense")).isEqualTo(200_000L);
        assertThat(ctx.getInt("yearClose.lockedPeriodCount")).isEqualTo(12);
    }

    @Test
    @DisplayName("연결산 거부 — 일부 월이 아직 OPEN 이면 COM-001 (월결산이 먼저여야 함)")
    void closeYear_withOpenMonth_fails() throws Exception {
        // 2028년 시드 (오염 분리)
        int year = 2028;
        for (int m = 1; m <= 12; m++) {
            YearMonth ym = new YearMonth(year, m);
            fiscalPeriodRepository.save(com.arca.master.period.domain.FiscalPeriod.builder()
                    .fiscalYear(year)
                    .periodMonth(m)
                    .startDate(LocalDate.of(year, m, 1))
                    .endDate(ym.lastDay())
                    .status(PeriodStatus.OPEN)
                    .build());
        }
        // 10개월만 마감, 2개월은 OPEN 으로 남겨둠
        for (int m = 1; m <= 10; m++) {
            voucherService.createManual(new VoucherCreateRequest(
                    LocalDate.of(year, m, 5), "dummy",
                    List.of(
                            new VoucherLineRequest(ACCOUNT_TRAVEL, DEPT_FIN, 1_000L, 0L, "d"),
                            new VoucherLineRequest(ACCOUNT_BANK, DEPT_FIN, 0L, 1_000L, "c")),
                    USER_APPROVER));
            closeMonth(year, m);
        }

        JobExecution exec = jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addLong("fiscalYear", (long) year)
                .addLong("runId", System.currentTimeMillis())
                .toJobParameters());

        assertThat(exec.getExitStatus().getExitCode()).isEqualTo("FAILED");
        // 실패 사유 메시지에 미마감 월 번호가 포함되는지
        assertThat(exec.getAllFailureExceptions()).anySatisfy(t ->
                assertThat(t.getMessage()).contains("미마감 월"));
    }

    /** YearMonth 가 Java 기본 제공(java.time.YearMonth)과 충돌하지 않도록 로컬 정의. */
    private record YearMonth(int year, int month) {
        LocalDate lastDay() {
            return java.time.YearMonth.of(year, month).atEndOfMonth();
        }
    }
}
