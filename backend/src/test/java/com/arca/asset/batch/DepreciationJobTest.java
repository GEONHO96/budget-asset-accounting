package com.arca.asset.batch;

import com.arca.asset.domain.Asset;
import com.arca.asset.domain.AssetCategory;
import com.arca.asset.domain.DepreciationMethod;
import com.arca.asset.repository.AssetCategoryRepository;
import com.arca.asset.repository.AssetRepository;
import com.arca.asset.repository.DepreciationEntryRepository;
import com.arca.master.department.domain.Department;
import com.arca.master.department.repository.DepartmentRepository;
import com.arca.voucher.domain.VoucherSourceType;
import com.arca.voucher.repository.VoucherRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.test.JobLauncherTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spring Batch 감가상각 Job 통합 테스트.
 *
 * <p>주의: 배치는 chunk 단위로 자체 트랜잭션을 가지므로 {@code @Transactional} 기반 롤백이
 * 작동하지 않는다. 따라서 데이터 오염 방지를 위해 <b>독립된 회계기간(2026-11)</b> 을 사용하고
 * 테스트 내부에서 직접 자산을 등록한다.
 *
 * <p>검증:
 * <ul>
 *   <li>Job 성공 완료 (ExitStatus.COMPLETED)</li>
 *   <li>대상 자산별 DepreciationEntry 1행 생성</li>
 *   <li>대상 자산별 Voucher 1건 생성 (차변=대변 일치)</li>
 *   <li>Asset.accumulated + bookValue = acquisitionCost 불변조건</li>
 * </ul>
 */
@SpringBootTest
@SpringBatchTest
@DisplayName("Spring Batch 월 감가상각 Job")
class DepreciationJobTest {

    @Autowired private JobLauncherTestUtils jobLauncherTestUtils;
    @Autowired private AssetRepository assetRepository;
    @Autowired private AssetCategoryRepository categoryRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private DepreciationEntryRepository depreciationEntryRepository;
    @Autowired private VoucherRepository voucherRepository;
    @Autowired private org.springframework.batch.core.Job monthlyDepreciationJob;

    @org.junit.jupiter.api.BeforeEach
    void setUpJob() {
        jobLauncherTestUtils.setJob(monthlyDepreciationJob);  // 컨텍스트에 Job이 여러 개이므로 명시
    }

    private static final int FISCAL_YEAR = 2026;
    private static final int PERIOD_MONTH = 11;  // 다른 테스트가 안 쓰는 기간 (오염 방지)

    @Test
    @DisplayName("정액법 자산 2건 상각 — 각 entry·voucher 생성, 차대변 일치, 자산 상태 갱신")
    void runJob_processesActiveAssets() throws Exception {
        // ---- given ----
        AssetCategory equipment = categoryRepository.findByCode("TANG-01").orElseThrow();
        Department dept = departmentRepository.findById(2L).orElseThrow();

        // 자산 A: 1,200,000원 / 12개월 → 월 100,000원 상각
        Asset a = Asset.register("AST-TEST-A", "노트북", equipment, dept,
                LocalDate.of(FISCAL_YEAR, 1, 1),
                1_200_000L, 0L, 12, DepreciationMethod.STRAIGHT_LINE, null);
        // 자산 B: 600,000원 / 12개월 → 월 50,000원 상각
        Asset b = Asset.register("AST-TEST-B", "모니터", equipment, dept,
                LocalDate.of(FISCAL_YEAR, 1, 1),
                600_000L, 0L, 12, DepreciationMethod.STRAIGHT_LINE, null);
        assetRepository.saveAll(List.of(a, b));
        Long aId = a.getId();
        Long bId = b.getId();

        // ---- when ----
        JobParameters params = new JobParametersBuilder()
                .addLong("fiscalYear", (long) FISCAL_YEAR)
                .addLong("periodMonth", (long) PERIOD_MONTH)
                .addLong("runId", System.currentTimeMillis())
                .toJobParameters();

        JobExecution exec = jobLauncherTestUtils.launchJob(params);

        // ---- then ----
        assertThat(exec.getExitStatus()).isEqualTo(ExitStatus.COMPLETED);
        long totalWrite = exec.getStepExecutions().stream().mapToLong(s -> s.getWriteCount()).sum();
        assertThat(totalWrite).isGreaterThanOrEqualTo(2L);   // 최소 2건 write

        // DepreciationEntry 검증 — 자산별 1행
        var entryA = depreciationEntryRepository.findByAssetIdAndPeriodId(aId,
                findPeriodId(FISCAL_YEAR, PERIOD_MONTH)).orElseThrow();
        var entryB = depreciationEntryRepository.findByAssetIdAndPeriodId(bId,
                findPeriodId(FISCAL_YEAR, PERIOD_MONTH)).orElseThrow();
        assertThat(entryA.getDepreciationAmountMinor()).isEqualTo(100_000L);
        assertThat(entryB.getDepreciationAmountMinor()).isEqualTo(50_000L);

        // Voucher 검증 — 차변=대변 (라인은 lazy라 totals 로만 비교)
        var vouchersA = voucherRepository.findBySourceTypeAndSourceId(VoucherSourceType.DEPRECIATION, aId);
        assertThat(vouchersA).hasSize(1);
        var vA = vouchersA.get(0);
        assertThat(vA.getTotalDebitMinor()).isEqualTo(100_000L);
        assertThat(vA.getTotalCreditMinor()).isEqualTo(100_000L);
        assertThat(vA.getVoucherNo()).startsWith("VCH-");
        assertThat(vA.getStatus().name()).isEqualTo("POSTED");

        // 자산 상태 갱신 — 불변조건 check
        Asset updatedA = assetRepository.findById(aId).orElseThrow();
        assertThat(updatedA.getAccumulatedDepreciationMinor()).isEqualTo(100_000L);
        assertThat(updatedA.getBookValueMinor()).isEqualTo(1_100_000L);
        assertThat(updatedA.getAccumulatedDepreciationMinor() + updatedA.getBookValueMinor())
                .as("accumulated + bookValue = acquisitionCost")
                .isEqualTo(updatedA.getAcquisitionCostMinor());
    }

    @Test
    @DisplayName("재실행 멱등성 — 같은 기간 두 번 실행해도 DepreciationEntry 중복 생성 안 됨")
    void runJob_idempotentForSamePeriod() throws Exception {
        AssetCategory equipment = categoryRepository.findByCode("TANG-01").orElseThrow();
        Department dept = departmentRepository.findById(2L).orElseThrow();

        Asset c = Asset.register("AST-TEST-C", "프린터", equipment, dept,
                LocalDate.of(FISCAL_YEAR, 1, 1),
                1_200_000L, 0L, 12, DepreciationMethod.STRAIGHT_LINE, null);
        assetRepository.save(c);

        int month = 10;   // 위 테스트와 분리
        long periodId = findPeriodId(FISCAL_YEAR, month);

        // 1차 실행
        jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addLong("fiscalYear", (long) FISCAL_YEAR)
                .addLong("periodMonth", (long) month)
                .addLong("runId", System.currentTimeMillis())
                .toJobParameters());
        long after1 = depreciationEntryRepository.countByPeriodId(periodId);

        // 2차 실행 (같은 기간, 다른 runId)
        jobLauncherTestUtils.launchJob(new JobParametersBuilder()
                .addLong("fiscalYear", (long) FISCAL_YEAR)
                .addLong("periodMonth", (long) month)
                .addLong("runId", System.currentTimeMillis() + 1)
                .toJobParameters());
        long after2 = depreciationEntryRepository.countByPeriodId(periodId);

        assertThat(after2)
                .as("재실행 후 entry 개수가 늘면 안 됨 (NOT EXISTS 필터 + UNIQUE 제약으로 방어)")
                .isEqualTo(after1);
    }

    @Autowired
    private com.arca.master.period.repository.FiscalPeriodRepository fiscalPeriodRepository;

    private Long findPeriodId(int year, int month) {
        return fiscalPeriodRepository.findByFiscalYearAndPeriodMonth(year, month)
                .orElseThrow().getId();
    }
}
