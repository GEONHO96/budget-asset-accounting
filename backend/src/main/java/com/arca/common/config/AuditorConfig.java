package com.arca.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;

import java.util.Optional;

/**
 * JPA Auditing의 `@CreatedBy` / `@LastModifiedBy`에 주입될 사용자 id 공급자.
 * Security 도입 전 단계에서는 시스템 사용자(0L)로 고정.
 * Security 도입 후 SecurityContextHolder에서 사용자 id를 꺼내도록 교체.
 */
@Configuration
public class AuditorConfig {

    public static final Long SYSTEM_USER_ID = 0L;

    @Bean
    public AuditorAware<Long> auditorProvider() {
        return () -> Optional.of(SYSTEM_USER_ID);
    }
}
