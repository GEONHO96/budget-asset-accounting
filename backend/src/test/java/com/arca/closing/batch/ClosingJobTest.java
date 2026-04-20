package com.arca.closing.batch;

import com.arca.closing.repository.TrialBalanceSnapshotRepository;
import com.arca.master.period.domain.PeriodStatus;
import com.arca.master.period.repository.FiscalPeriodRepository;
import com.arca.voucher.domain.Voucher;
import com.arca.voucher.domain.VoucherLine;
import com.arca.voucher.domain.VoucherSourceType;
import com.arca.voucher.dto.VoucherCreateRequest;
import com.arca.voucher.dto.VoucherLineRequest;
import com.arca.voucher.service.VoucherService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 월마감 배치 통합 테스트.
 *
 * <p>시나리오: 수기 전표로 실제 분개(차변=대변) 1건을 등록 → 마감 배치 실행 →
 * <ul>
 *   <li>기간 상태 OPEN → CLOSED</li>
 *   <li>시산표 스냅샷 row 생성 (계정·부서별)</li>
 *   <li>전체 차변 합 = 대변 합 (회계 불변조건)</li>
 *   <li>마감 후 같은 기간으로 전표 전기 시도 → 거부</li>
 * </ul>
 *
 * <p>주의: 배치가 자체 트랜잭션으로 커밋하므로 {@code @Transactional} 미사용.
 * 테스트 간 오염 방지를 위해 다른 테스트가 안 쓰는 기간(2026-09)을 사용.
 */
@SpringBootTest
@SpringBatchTest
@DisplayName("Spring Batch 월마감 Job")
class ClosingJobTest {

    @Autowired private JobLauncherTestUtils jobLauncherTestUtils;
    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private VoucherService voucherService;
    @Autowired private TrialBalanceSnapshotRepository snapshotRepository;
    @Autowired private FiscalPeriodRepository fiscalPeriodRepository;
    @Autowired private org.springframework.batch.core.Job monthlyClosingJob;

    private MockMvc mvc;

    private static final int FISCAL_YEAR = 2026;
    private static final int PERIOD_MONTH = 9;

    private static final Long ACCOUNT_TRAVEL = 19L;   // 여비교통비 (비용, DEBIT normal)
    private static final Long ACCOUNT_BANK = 4L;      // 보통예금 (자산, DEBIT normal)
    private static final Long USER_APPROVER = 2L;
    private static final Long DEPT_FIN = 2L;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        jobLauncherTestUtils.setJob(monthlyClosingJob);  // 컨텍스트에 Job이 여러 개이므로 명시
    }

    @Test
    @DisplayName("수기 전표 1건 등록 → 마감 → 시산표 스냅샷 + 기간 상태 CLOSED + 조회 API 균형")
    void close_createsSnapshotsAndTransitionsPeriod() throws Exception {
        // ---- given: 수기 전표 1건 (차:여비교통비 100k / 대:보통예금 100k) ----
        voucherService.createManual(new VoucherCreateRequest(
                LocalDate.of(FISCAL_YEAR, PERIOD_MONTH, 15),
                "M7 마감 테스트 전표",
                List.of(
                        new VoucherLineRequest(ACCOUNT_TRAVEL, DEPT_FIN, 100_000L, 0L, "출장"),
                        new VoucherLineRequest(ACCOUNT_BANK, DEPT_FIN, 0L, 100_000L, "지급")
                ),
                USER_APPROVER));

        // ---- when: 마감 배치 실행 ----
        JobExecution exec = jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addLong("fiscalYear", (long) FISCAL_YEAR)
                .addLong("periodMonth", (long) PERIOD_MONTH)
                .addLong("runId", System.currentTimeMillis())
                .toJobParameters());

        // ---- then ----
        assertThat(exec.getExitStatus()).isEqualTo(ExitStatus.COMPLETED);

        // 기간 상태 전이
        var period = fiscalPeriodRepository
                .findByFiscalYearAndPeriodMonth(FISCAL_YEAR, PERIOD_MONTH).orElseThrow();
        assertThat(period.getStatus()).isEqualTo(PeriodStatus.CLOSED);
        assertThat(period.getClosedAt()).isNotNull();

        // 시산표 스냅샷 생성 — 전표 라인이 2개 (account 기준 2행)
        var snapshots = snapshotRepository.findByPeriodIdOrderByAccount_CodeAsc(period.getId());
        assertThat(snapshots).hasSize(2);

        // 시산표 균형 (회계 불변조건)
        long totalDebit = snapshots.stream().mapToLong(s -> s.getDebitSumMinor()).sum();
        long totalCredit = snapshots.stream().mapToLong(s -> s.getCreditSumMinor()).sum();
        assertThat(totalDebit).as("시산표 차변 총합").isEqualTo(100_000L);
        assertThat(totalCredit).as("시산표 대변 총합").isEqualTo(100_000L);
        assertThat(totalDebit).as("균형").isEqualTo(totalCredit);

        // 조회 API — 균형 플래그 확인
        mvc.perform(get("/api/trial-balances")
                        .param("fiscalYear", String.valueOf(FISCAL_YEAR))
                        .param("periodMonth", String.valueOf(PERIOD_MONTH))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.balanced").value(true))
                .andExpect(jsonPath("$.data.rowCount").value(2))
                .andExpect(jsonPath("$.data.totalDebitMinor").value(100_000))
                .andExpect(jsonPath("$.data.totalCreditMinor").value(100_000));
    }

    @Test
    @DisplayName("마감 후 같은 기간으로 전표 전기 시도 — 거부")
    void afterClose_voucherPostToPeriod_rejected() throws Exception {
        final int month = 8;  // 위 테스트와 분리

        // 선 전표 1건 생성 (마감 전이어야 가능)
        voucherService.createManual(new VoucherCreateRequest(
                LocalDate.of(FISCAL_YEAR, month, 10),
                "선 전표",
                List.of(
                        new VoucherLineRequest(ACCOUNT_TRAVEL, DEPT_FIN, 50_000L, 0L, "d"),
                        new VoucherLineRequest(ACCOUNT_BANK, DEPT_FIN, 0L, 50_000L, "c")
                ),
                USER_APPROVER));

        // 마감
        jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addLong("fiscalYear", (long) FISCAL_YEAR)
                .addLong("periodMonth", (long) month)
                .addLong("runId", System.currentTimeMillis())
                .toJobParameters());

        // 이제 같은 기간으로 수기 전표 생성 시도 → 실패해야 함
        String json = objectMapper.writeValueAsString(new VoucherCreateRequest(
                LocalDate.of(FISCAL_YEAR, month, 20),
                "마감 후 전표",
                List.of(
                        new VoucherLineRequest(ACCOUNT_TRAVEL, DEPT_FIN, 10_000L, 0L, "d"),
                        new VoucherLineRequest(ACCOUNT_BANK, DEPT_FIN, 0L, 10_000L, "c")
                ),
                USER_APPROVER));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/vouchers")
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("COM-001"))
                .andExpect(jsonPath("$.error.message",
                        org.hamcrest.Matchers.containsString("OPEN 상태 기간")));
    }

    @Test
    @DisplayName("이미 마감된 기간 재마감 시도 — ExitStatus FAILED")
    void close_alreadyClosed_fails() throws Exception {
        final int month = 7;

        // 먼저 전표 생성 후 마감 (성공)
        voucherService.createManual(new VoucherCreateRequest(
                LocalDate.of(FISCAL_YEAR, month, 10),
                "선 전표",
                List.of(
                        new VoucherLineRequest(ACCOUNT_TRAVEL, DEPT_FIN, 30_000L, 0L, "d"),
                        new VoucherLineRequest(ACCOUNT_BANK, DEPT_FIN, 0L, 30_000L, "c")
                ),
                USER_APPROVER));
        jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addLong("fiscalYear", (long) FISCAL_YEAR)
                .addLong("periodMonth", (long) month)
                .addLong("runId", System.currentTimeMillis())
                .toJobParameters());

        // 재마감 시도
        JobExecution second = jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addLong("fiscalYear", (long) FISCAL_YEAR)
                .addLong("periodMonth", (long) month)
                .addLong("runId", System.currentTimeMillis() + 1)
                .toJobParameters());

        assertThat(second.getExitStatus().getExitCode()).isEqualTo("FAILED");
    }

    // 미사용 헬퍼 — 추후 opening 테스트 용
    @SuppressWarnings("unused")
    private JsonNode fetchSummary(int year, int month) throws Exception {
        var r = mvc.perform(get("/api/trial-balances")
                .param("fiscalYear", String.valueOf(year))
                .param("periodMonth", String.valueOf(month))).andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString()).path("data");
    }
}
