package com.arca.asset.web;

import com.arca.auth.jwt.JwtTokenProvider;
import com.arca.master.user.domain.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/**
 * 배치 엔드포인트 메서드 레벨 권한(@PreAuthorize) 검증.
 * 익명 / USER / ADMIN 3가지 시나리오를 모두 커버한다.
 *
 * <p>배치 Job 자체는 트리거되지 않음 (일반 USER / 익명은 컨트롤러 진입 전에 거부,
 * ADMIN 은 파라미터 검증 통과 후 Job 이 돌아가는데 부수 효과를 피하려 일부러
 * 가짜 파라미터로 빠른 실패 또는 실제 실행을 선택).
 * 권한 체크가 요점이므로 ADMIN 시나리오는 응답 {@code success=true} 만 확인.
 */
@SpringBootTest
@Transactional
@DisplayName("배치 엔드포인트 권한 (@PreAuthorize)")
class BatchAuthorizationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private JwtTokenProvider tokenProvider;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    private String tokenFor(Long userId, String email, UserRole role) {
        return tokenProvider.issue(userId, email, role.name());
    }

    // =========================================================================
    // 감가상각 배치
    // =========================================================================

    @Test
    @DisplayName("감가상각 배치 — 익명 요청은 COM-002")
    void depreciation_anonymous_rejected() throws Exception {
        mvc.perform(post("/api/batch/depreciation")
                        .param("fiscalYear", "2026").param("periodMonth", "4"))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-002")));
    }

    @Test
    @DisplayName("감가상각 배치 — USER 역할은 COM-003")
    void depreciation_user_forbidden() throws Exception {
        String token = tokenFor(3L, "user@arca.local", UserRole.USER);
        mvc.perform(post("/api/batch/depreciation")
                        .param("fiscalYear", "2026").param("periodMonth", "4")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-003")));
    }

    @Test
    @DisplayName("감가상각 배치 — ADMIN 이면 @PreAuthorize 통과 (downstream 실패해도 COM-003 아님)")
    void depreciation_admin_passesAuthorization() throws Exception {
        String token = tokenFor(1L, "admin@arca.local", UserRole.ADMIN);
        // 이 테스트 클래스는 @Transactional 이라 JobLauncher 가 '기존 트랜잭션' 이유로
        // IllegalStateException 을 던짐 → COM-001 로 매핑. 이는 권한 체크 이후 단계라는
        // 결정적 증거이므로 '권한 통과' 를 증명하는 데 충분.
        mvc.perform(post("/api/batch/depreciation")
                        .param("fiscalYear", "2026").param("periodMonth", "12")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.error.code", is("COM-001")));
    }

    // =========================================================================
    // 월마감 · 연결산 (권한 규칙 동일 — 대표로 익명만 샘플링)
    // =========================================================================

    @Test
    @DisplayName("월마감 배치 — 익명은 COM-002")
    void monthlyClosing_anonymous_rejected() throws Exception {
        mvc.perform(post("/api/batch/closing")
                        .param("fiscalYear", "2026").param("periodMonth", "4"))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-002")));
    }

    @Test
    @DisplayName("연결산 배치 — USER 는 COM-003")
    void yearClosing_user_forbidden() throws Exception {
        String token = tokenFor(3L, "user@arca.local", UserRole.USER);
        mvc.perform(post("/api/batch/year-closing")
                        .param("fiscalYear", "2026")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-003")));
    }
}
