package com.arca.closing.batch;

import com.arca.closing.service.ClosingService;
import com.arca.closing.service.ClosingService.ClosingResult;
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
 * 월마감 Tasklet. {@link ClosingService#close} 를 1회 호출하고 종료.
 * chunk-based Reader/Processor/Writer 패턴이 부자연스러운 '단발 업무 프로세스'를
 * Spring Batch 안에서 표현하는 표준적 방법.
 */
@Slf4j
@Component
@StepScope
@RequiredArgsConstructor
public class ClosingTasklet implements Tasklet {

    @Value("#{jobParameters['fiscalYear']}")
    private Long fiscalYear;

    @Value("#{jobParameters['periodMonth']}")
    private Long periodMonth;

    private final ClosingService closingService;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        ClosingResult result = closingService.close(fiscalYear.intValue(), periodMonth.intValue());
        log.info("월마감 완료: period={}, snapshots={}, 차변={}, 대변={}, 균형={}",
                result.periodId(), result.snapshotCount(),
                result.totalDebit(), result.totalCredit(), result.isBalanced());

        // Job execution context 는 DB 직렬화 대상이라 원시 타입만 저장
        var execCtx = chunkContext.getStepContext().getStepExecution().getJobExecution()
                .getExecutionContext();
        execCtx.putLong("closing.periodId", result.periodId());
        execCtx.putInt("closing.fiscalYear", result.fiscalYear());
        execCtx.putInt("closing.periodMonth", result.periodMonth());
        execCtx.putInt("closing.snapshotCount", result.snapshotCount());
        execCtx.putLong("closing.totalDebit", result.totalDebit());
        execCtx.putLong("closing.totalCredit", result.totalCredit());
        execCtx.put("closing.balanced", result.isBalanced());

        return RepeatStatus.FINISHED;
    }
}
