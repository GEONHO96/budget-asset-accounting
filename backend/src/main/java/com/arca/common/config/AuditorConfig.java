package com.arca.common.config;

import com.arca.auth.jwt.ArcaUserPrincipal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * JPA Auditing의 `@CreatedBy` / `@LastModifiedBy`에 주입될 사용자 id 공급자.
 * SecurityContext 에 인증된 사용자가 있으면 해당 id 를, 없으면 SYSTEM(0L).
 *
 * <p>SYSTEM 주체가 쓰이는 경우:
 * <ul>
 *   <li>Flyway 시드 (로그인 전이므로 컨텍스트 비어있음)</li>
 *   <li>Spring Batch Job (스케줄러/수동 트리거 모두)</li>
 *   <li>인증이 비활성화된 테스트</li>
 * </ul>
 */
@Configuration
public class AuditorConfig {

    public static final Long SYSTEM_USER_ID = 0L;

    @Bean
    public AuditorAware<Long> auditorProvider() {
        return () -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth == null || !auth.isAuthenticated()) {
                return Optional.of(SYSTEM_USER_ID);
            }
            if (auth.getPrincipal() instanceof ArcaUserPrincipal principal) {
                return Optional.of(principal.userId());
            }
            return Optional.of(SYSTEM_USER_ID);
        };
    }
}
