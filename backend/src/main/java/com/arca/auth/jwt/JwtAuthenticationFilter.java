package com.arca.auth.jwt;

import com.arca.master.user.domain.UserRole;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 요청의 Authorization 헤더에서 Bearer 토큰을 꺼내 SecurityContext에 Authentication을 설정.
 * 유효하지 않으면 통과 (후속 필터 체인이 익명 처리).
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String HEADER = "Authorization";
    private static final String PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {

        String token = extractToken(req);
        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            Claims claims = tokenProvider.parseOrNull(token);
            if (claims != null) {
                setAuthentication(req, claims);
            }
        }
        chain.doFilter(req, res);
    }

    private String extractToken(HttpServletRequest req) {
        String header = req.getHeader(HEADER);
        if (header == null || !header.startsWith(PREFIX)) return null;
        return header.substring(PREFIX.length()).trim();
    }

    private void setAuthentication(HttpServletRequest req, Claims claims) {
        Long userId = tokenProvider.extractUserId(claims);
        String email = claims.getSubject();
        String roleName = tokenProvider.extractRole(claims);
        UserRole role = roleName != null ? UserRole.valueOf(roleName) : UserRole.USER;

        // 원장 조회 없이도 필요한 정보는 principal 에 모두 박아둠 — 매 요청 DB 조회 불필요
        ArcaUserPrincipal principal = new ArcaUserPrincipal(userId, email, "", role, true);
        var auth = new UsernamePasswordAuthenticationToken(
                principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(req));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
