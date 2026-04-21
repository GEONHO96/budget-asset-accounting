package com.arca.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 문서 구성. Swagger UI 의 Authorize 버튼에 JWT Bearer 를 연결.
 *
 * <p>접근:
 * <ul>
 *   <li>Swagger UI — {@code /swagger-ui.html}</li>
 *   <li>JSON 스펙   — {@code /v3/api-docs}</li>
 * </ul>
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI arcaOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Arca — 금융회계 API")
                        .version("1.0.0")
                        .description("""
                                예산 · 집행 · 자산 · 전표 · 월마감 · 연결산 전 주기를 제공하는 금융회계 API.
                                모든 응답은 공통 규약을 따릅니다 — HTTP 200 + `{ success, data | error }`.
                                인증: `POST /api/auth/login` 후 응답의 `accessToken` 을 상단 Authorize 버튼에 입력.
                                """)
                        .license(new License().name("MIT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("/api/auth/login 의 accessToken 값을 붙여 넣으세요.")));
    }
}
