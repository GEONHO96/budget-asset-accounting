package com.arca.asset.batch;

import com.arca.asset.domain.Asset;
import com.arca.asset.repository.AssetRepository;
import com.arca.asset.service.DepreciationCalculator;
import com.arca.master.period.domain.FiscalPeriod;
import com.arca.master.period.repository.FiscalPeriodRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemReader;
import org.springframework.batch.item.support.IteratorItemReader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 월 감가상각 배치 Job 구성.
 *
 * <pre>
 *   jobParameters: fiscalYear (Long), periodMonth (Long), runId (Long)
 *
 *   monthlyDepreciationJob
 *     └── depreciationStep  (chunk = 50)
 *           reader:    {@link AssetRepository#findDepreciableForPeriod} 로
 *                      ACTIVE + 상각 미완료 자산 조회 (idempotent: UNIQUE 제약으로 중복 방지)
 *           processor: {@link DepreciationProcessor} → 당월 상각액 계산
 *           writer:    {@link DepreciationWriter} → DepreciationEntry + Voucher 생성
 *                      & 자산 상태 업데이트
 * </pre>
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class DepreciationJobConfig {

    public static final String JOB_NAME = "monthlyDepreciationJob";
    public static final String STEP_NAME = "depreciationStep";
    private static final int CHUNK_SIZE = 50;

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;
    private final AssetRepository assetRepository;
    private final FiscalPeriodRepository fiscalPeriodRepository;
    private final DepreciationCalculator calculator;

    @Bean
    public Job monthlyDepreciationJob(Step depreciationStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(depreciationStep)
                .build();
    }

    @Bean
    public Step depreciationStep(ItemReader<Asset> assetReader,
                                  DepreciationWriter writer) {
        return new StepBuilder(STEP_NAME, jobRepository)
                .<Asset, DepreciationResult>chunk(CHUNK_SIZE, transactionManager)
                .reader(assetReader)
                .processor(new DepreciationProcessor(calculator))
                .writer(writer)
                .build();
    }

    /**
     * 대상 자산을 job parameter 기준으로 메모리에 적재 후 iterator로 공급.
     * 운영 규모가 커지면 RepositoryItemReader(paging)로 교체.
     */
    @Bean
    @StepScope
    public ItemReader<Asset> assetReader(
            @Value("#{jobParameters['fiscalYear']}") Long fiscalYear,
            @Value("#{jobParameters['periodMonth']}") Long periodMonth) {

        FiscalPeriod period = fiscalPeriodRepository
                .findByFiscalYearAndPeriodMonth(fiscalYear.intValue(), periodMonth.intValue())
                .orElseThrow(() -> new IllegalStateException(
                        "회계기간을 찾을 수 없음: %d-%02d".formatted(fiscalYear, periodMonth)));

        var assets = assetRepository.findDepreciableForPeriod(period.getId(), period.getEndDate());
        log.info("감가상각 대상 자산: {}건 ({}-{})", assets.size(), fiscalYear, periodMonth);
        return new IteratorItemReader<>(assets);
    }
}
