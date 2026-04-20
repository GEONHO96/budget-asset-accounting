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
 * 연결산 Job 구성. 두 번째 tasklet-based Job — 월마감(M7) 과 동일한 패턴.
 */
@Configuration
@RequiredArgsConstructor
public class YearClosingJobConfig {

    public static final String JOB_NAME = "yearClosingJob";
    public static final String STEP_NAME = "yearClosingStep";

    private final JobRepository jobRepository;
    private final PlatformTransactionManager transactionManager;

    @Bean
    public Job yearClosingJob(Step yearClosingStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(yearClosingStep)
                .build();
    }

    @Bean
    public Step yearClosingStep(YearClosingTasklet tasklet) {
        return new StepBuilder(STEP_NAME, jobRepository)
                .tasklet(tasklet, transactionManager)
                .build();
    }
}
