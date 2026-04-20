package com.arca.auth.web;

import com.arca.auth.dto.LoginRequest;
import com.arca.auth.dto.RegisterRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 인증 (JWT) 통합 테스트.
 * <p>다른 도메인 테스트와 달리 {@code springSecurity()}를 적용해 실제 보안 필터까지 동작시킴.
 */
@SpringBootTest
@Transactional
@DisplayName("인증 API (JWT) 통합 테스트")
class AuthControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())  // SecurityFilterChain 를 MockMvc 에 연결
                .build();
    }

    private String toJson(Object o) throws Exception {
        return objectMapper.writeValueAsString(o);
    }

    // =========================================================================
    // 회원가입
    // =========================================================================

    @Test
    @DisplayName("회원가입 — 신규 이메일이면 저장되고 UserInfo 반환")
    void register_ok() throws Exception {
        var req = new RegisterRequest("newbie@arca.test", "strong_pw_1!", "신규입사자", null);

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.email", is("newbie@arca.test")))
                .andExpect(jsonPath("$.data.role", is("USER")));
    }

    @Test
    @DisplayName("회원가입 — V2 시드 이메일 중복이면 USR-002")
    void register_duplicateEmail_fails() throws Exception {
        // V2 에 admin@arca.local 있음
        var req = new RegisterRequest("admin@arca.local", "password1!", "중복시도", null);

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("USR-002")));
    }

    @Test
    @DisplayName("회원가입 — 비밀번호 8자 미만은 COM-001")
    void register_shortPassword_fails() throws Exception {
        var req = new RegisterRequest("user@arca.test", "short", "짧은", null);

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-001")));
    }

    // =========================================================================
    // 로그인 (JWT 발급)
    // =========================================================================

    @Test
    @DisplayName("로그인 — 신규 가입 직후 같은 자격으로 로그인하면 JWT 발급")
    void login_afterRegister_issuesJwt() throws Exception {
        // 사전: 가입
        mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new RegisterRequest("jwt.user@arca.test", "strong_pw_1!", "JWT유저", null))));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new LoginRequest("jwt.user@arca.test", "strong_pw_1!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.accessToken", notNullValue()))
                .andExpect(jsonPath("$.data.accessToken",
                        matchesPattern("^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+$")))  // JWT 형식
                .andExpect(jsonPath("$.data.expiresInSeconds", greaterThan(0)))
                .andExpect(jsonPath("$.data.user.email", is("jwt.user@arca.test")));
    }

    @Test
    @DisplayName("로그인 — 비밀번호 틀리면 COM-002")
    void login_wrongPassword_fails() throws Exception {
        mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new RegisterRequest("wpw@arca.test", "strong_pw_1!", "test", null))));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new LoginRequest("wpw@arca.test", "WRONG_PASS"))))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-002")));
    }

    @Test
    @DisplayName("로그인 — 존재하지 않는 이메일이면 COM-002")
    void login_unknownEmail_fails() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new LoginRequest("ghost@arca.test", "whatever1!"))))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-002")));
    }

    // =========================================================================
    // 보호된 경로 접근
    // =========================================================================

    @Test
    @DisplayName("보호 경로 — 토큰 없이 호출하면 COM-002")
    void protectedEndpoint_withoutToken_rejected() throws Exception {
        mvc.perform(get("/api/budgets").param("fiscalYear", "2026").param("periodMonth", "4"))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-002")));
    }

    @Test
    @DisplayName("보호 경로 — 유효한 JWT를 Bearer로 붙이면 200")
    void protectedEndpoint_withValidToken_ok() throws Exception {
        // 가입 → 로그인 → 토큰 확보
        mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new RegisterRequest("bearer@arca.test", "strong_pw_1!", "토큰자", null))));
        MvcResult loginResult = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new LoginRequest("bearer@arca.test", "strong_pw_1!")))).andReturn();
        JsonNode body = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = body.path("data").path("accessToken").asText();

        mvc.perform(get("/api/budgets")
                        .param("fiscalYear", "2026").param("periodMonth", "4")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.success", is(true)));
    }

    @Test
    @DisplayName("보호 경로 — 위조된 JWT는 COM-002")
    void protectedEndpoint_withInvalidToken_rejected() throws Exception {
        mvc.perform(get("/api/budgets")
                        .param("fiscalYear", "2026").param("periodMonth", "4")
                        .header("Authorization", "Bearer fake.token.value"))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-002")));
    }

    @Test
    @DisplayName("헬스 체크 — 공개 경로라 토큰 없이 200")
    void health_isPublic() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("UP")));
    }
}
