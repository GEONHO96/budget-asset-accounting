package com.arca.common.web;

import com.arca.common.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 부트 성공 확인용 헬스 엔드포인트. Actuator와 별개로 공통 응답 규약을 따름.
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    @GetMapping
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.ok(Map.of(
                "service", "arca-backend",
                "status", "UP",
                "timestamp", LocalDateTime.now()
        ));
    }
}
