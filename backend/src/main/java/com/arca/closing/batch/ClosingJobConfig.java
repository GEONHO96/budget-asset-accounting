package com.arca.closing.batch;

import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 월마감 배치 Job 구성.
 * <pre>
 *   monthlyClosingJob
 *     └── closingStep  (tasklet)
 *           ClosingTasklet → ClosingService.close() 호출 1회
 * </pre>
 */
@Configuration
@RequiredArgsConstructor
public class ClosingJobConfig {

    public static final String JOB_NAME = "monthlyClosingJob";
    public static final String STEP_NAME = "closingStep";

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;

    @Bean
    public Job monthlyClosingJob(Step closingStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(closingStep)
                .build();
    }

    @Bean
    public Step closingStep(ClosingTasklet closingTasklet) {
        return new StepBuilder(STEP_NAME, jobRepository)
                .tasklet(closingTasklet, transactionManager)
                .build();
    }
}
