package com.arca.closing.web;

import com.arca.common.response.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 월마감 배치 수동 트리거. {@code ClosingTasklet} → {@code ClosingService.close()} 를 호출.
 */
@Slf4j
@RestController
@RequestMapping("/api/batch/closing")
@RequiredArgsConstructor
public class ClosingBatchController {

    private final JobLauncher jobLauncher;
    private final Job monthlyClosingJob;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, Object>> run(
            @RequestParam @NotNull @Min(2000) @Max(9999) Integer fiscalYear,
            @RequestParam @NotNull @Min(1) @Max(12) Integer periodMonth) throws Exception {

        var params = new JobParametersBuilder()
                .addLong("fiscalYear", fiscalYear.longValue())
                .addLong("periodMonth", periodMonth.longValue())
                .addLong("runId", System.currentTimeMillis())
                .toJobParameters();

        JobExecution execution = jobLauncher.run(monthlyClosingJob, params);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jobExecutionId", execution.getId());
        body.put("status", execution.getStatus().toString());
        body.put("exitCode", execution.getExitStatus().getExitCode());
        body.put("startTime", String.valueOf(execution.getStartTime()));
        body.put("endTime", String.valueOf(execution.getEndTime()));

        var ctx = execution.getExecutionContext();
        if (ctx.containsKey("closing.snapshotCount")) {
            body.put("snapshotCount", ctx.getInt("closing.snapshotCount"));
            body.put("totalDebit", ctx.getLong("closing.totalDebit"));
            body.put("totalCredit", ctx.getLong("closing.totalCredit"));
            body.put("balanced", ctx.get("closing.balanced"));
        }
        return ApiResponse.ok(body);
    }
}
