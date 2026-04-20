package com.arca.auth.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;

/**
 * JWT 생성·검증 전담 컴포넌트. HS256.
 *
 * <p>Claim 구조:
 * <ul>
 *   <li>{@code sub} — 사용자 email (로그인 ID)</li>
 *   <li>{@code uid} — 사용자 PK</li>
 *   <li>{@code role} — {@link com.arca.master.user.domain.UserRole}</li>
 * </ul>
 */
@Slf4j
@Component
public class JwtTokenProvider {

    private static final String CLAIM_USER_ID = "uid";
    private static final String CLAIM_ROLE = "role";

    private final SecretKey secretKey;
    private final long expirationMillis;
    private final String issuer;

    public JwtTokenProvider(JwtProperties properties) {
        byte[] keyBytes = Base64.getDecoder().decode(properties.secret());
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMillis = properties.expirationMillis();
        this.issuer = properties.issuer();
    }

    public String issue(Long userId, String email, String role) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMillis);
        return Jwts.builder()
                .issuer(issuer)
                .subject(email)
                .claim(CLAIM_USER_ID, userId)
                .claim(CLAIM_ROLE, role)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(secretKey)
                .compact();
    }

    /** 서명·만료 검증 후 claims 를 반환. 실패 시 {@code null}. */
    public Claims parseOrNull(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(secretKey)
                    .requireIssuer(issuer)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("JWT 검증 실패: {}", e.getMessage());
            return null;
        }
    }

    public Long extractUserId(Claims claims) {
        Object uid = claims.get(CLAIM_USER_ID);
        if (uid instanceof Number n) return n.longValue();
        throw new IllegalStateException("유효하지 않은 uid claim: " + uid);
    }

    public String extractRole(Claims claims) {
        Object role = claims.get(CLAIM_ROLE);
        return role == null ? null : role.toString();
    }

    public long expirationMillis() {
        return expirationMillis;
    }
}
