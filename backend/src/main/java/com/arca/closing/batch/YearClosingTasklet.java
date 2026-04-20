package com.arca.closing.batch;

import com.arca.closing.service.YearClosingService;
import com.arca.closing.service.YearClosingService.YearClosingResult;
import com.arca.common.config.AuditorConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.StepContribution;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 연결산 Tasklet. {@link YearClosingService#closeYear} 를 1회 호출하고 종료.
 * 전기 주체는 SYSTEM(0L) — 배치 실행자가 매번 다를 수 있으므로 감사 주체는 시스템.
 */
@Slf4j
@Component
@StepScope
@RequiredArgsConstructor
public class YearClosingTasklet implements Tasklet {

    @Value("#{jobParameters['fiscalYear']}")
    private Long fiscalYear;

    private final YearClosingService yearClosingService;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        YearClosingResult result = yearClosingService.closeYear(
                fiscalYear.intValue(), AuditorConfig.SYSTEM_USER_ID);
        log.info("연결산 완료: 연도={}, 순손익={}, 결산전표={}, LOCK된 월 수={}",
                result.fiscalYear(), result.netIncome(),
                result.closingVoucherId(), result.lockedPeriodCount());

        var execCtx = chunkContext.getStepContext().getStepExecution().getJobExecution()
                .getExecutionContext();
        execCtx.putInt("yearClose.fiscalYear", result.fiscalYear());
        execCtx.putLong("yearClose.closingVoucherId", result.closingVoucherId());
        execCtx.putLong("yearClose.totalRevenue", result.totalRevenue());
        execCtx.putLong("yearClose.totalExpense", result.totalExpense());
        execCtx.putLong("yearClose.netIncome", result.netIncome());
        execCtx.putInt("yearClose.lockedPeriodCount", result.lockedPeriodCount());

        return RepeatStatus.FINISHED;
    }
}
