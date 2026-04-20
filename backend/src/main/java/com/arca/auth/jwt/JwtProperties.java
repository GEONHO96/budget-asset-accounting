package com.arca.auth.jwt;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 설정. {@code application.yml} 의 {@code arca.jwt.*} 키에 매핑.
 */
@ConfigurationProperties(prefix = "arca.jwt")
public record JwtProperties(
        /** Base64-인코딩된 HMAC-SHA256 키 (최소 256 bit). */
        String secret,
        /** 토큰 유효기간 (밀리초). */
        long expirationMillis,
        /** 토큰 발행자 식별자. */
        String issuer
) {
}
