package com.arca.asset.web;

import com.arca.asset.batch.DepreciationJobConfig;
import com.arca.common.response.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 월 감가상각 배치 수동 트리거. 운영에선 스케줄러(cron) + 장애 대응 전용 재실행 버튼.
 */
@Slf4j
@RestController
@RequestMapping("/api/batch/depreciation")
@RequiredArgsConstructor
public class DepreciationBatchController {

    private final JobLauncher jobLauncher;
    private final Job monthlyDepreciationJob;

    /**
     * 월 감가상각 Job 실행.
     * <pre>
     *   POST /api/batch/depreciation?fiscalYear=2026&periodMonth=4
     * </pre>
     * 응답에 status, exitCode, 처리 자산 수를 반환.
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, Object>> run(
            @RequestParam @NotNull @Min(2000) @Max(9999) Integer fiscalYear,
            @RequestParam @NotNull @Min(1) @Max(12) Integer periodMonth) throws Exception {

        JobParameters params = new JobParametersBuilder()
                .addLong("fiscalYear", fiscalYear.longValue())
                .addLong("periodMonth", periodMonth.longValue())
                .addLong("runId", System.currentTimeMillis())   // 동일 파라미터 재실행 허용
                .toJobParameters();

        JobExecution execution = jobLauncher.run(monthlyDepreciationJob, params);

        log.info("상각 배치 실행 결과: status={}, exit={}, read={}, write={}",
                execution.getStatus(), execution.getExitStatus().getExitCode(),
                execution.getStepExecutions().stream().mapToLong(s -> s.getReadCount()).sum(),
                execution.getStepExecutions().stream().mapToLong(s -> s.getWriteCount()).sum());

        return ApiResponse.ok(Map.of(
                "jobExecutionId", execution.getId(),
                "status", execution.getStatus().toString(),
                "exitCode", execution.getExitStatus().getExitCode(),
                "readCount", execution.getStepExecutions().stream().mapToLong(s -> s.getReadCount()).sum(),
                "writeCount", execution.getStepExecutions().stream().mapToLong(s -> s.getWriteCount()).sum(),
                "startTime", String.valueOf(execution.getStartTime()),
                "endTime", String.valueOf(execution.getEndTime())
        ));
    }
}
