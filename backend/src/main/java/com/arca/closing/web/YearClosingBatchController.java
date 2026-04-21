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
 * 연결산 배치 수동 트리거. 권한은 ADMIN 만 허용 (컨트롤러 레벨 @Secured 추후 확장).
 */
@Slf4j
@RestController
@RequestMapping("/api/batch/year-closing")
@RequiredArgsConstructor
public class YearClosingBatchController {

    private final JobLauncher jobLauncher;
    private final Job yearClosingJob;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, Object>> run(
            @RequestParam @NotNull @Min(2000) @Max(9999) Integer fiscalYear) throws Exception {

        var params = new JobParametersBuilder()
                .addLong("fiscalYear", fiscalYear.longValue())
                .addLong("runId", System.currentTimeMillis())
                .toJobParameters();

        JobExecution execution = jobLauncher.run(yearClosingJob, params);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jobExecutionId", execution.getId());
        body.put("status", execution.getStatus().toString());
        body.put("exitCode", execution.getExitStatus().getExitCode());

        var ctx = execution.getExecutionContext();
        if (ctx.containsKey("yearClose.closingVoucherId")) {
            body.put("closingVoucherId", ctx.getLong("yearClose.closingVoucherId"));
            body.put("totalRevenue", ctx.getLong("yearClose.totalRevenue"));
            body.put("totalExpense", ctx.getLong("yearClose.totalExpense"));
            body.put("netIncome", ctx.getLong("yearClose.netIncome"));
            body.put("lockedPeriodCount", ctx.getInt("yearClose.lockedPeriodCount"));
        }
        return ApiResponse.ok(body);
    }
}
