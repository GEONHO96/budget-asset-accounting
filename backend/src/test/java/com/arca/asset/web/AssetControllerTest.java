package com.arca.asset.web;

import com.arca.asset.domain.DisposalType;
import com.arca.asset.dto.AssetCreateRequest;
import com.arca.asset.dto.AssetDisposalRequest;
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

import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 자산 등록 · 처분 API 통합 테스트.
 *
 * <p>V2+V3 시드:
 * <ul>
 *   <li>dept id=2 (재무회계본부)</li>
 *   <li>asset category id=1 (비품, 유형, 60개월 정액법, FK 3종)</li>
 *   <li>asset category id=3 (소프트웨어, 무형, 60개월 정액법)</li>
 *   <li>user id=2 (APPROVER)</li>
 * </ul>
 */
@SpringBootTest
@Transactional
@DisplayName("자산 API 통합 테스트")
class AssetControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mvc;

    private static final Long DEPT_FIN = 2L;
    private static final Long CATEGORY_TANG_EQUIPMENT = 1L;
    private static final Long USER_APPROVER = 2L;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private String toJson(Object o) throws Exception {
        return objectMapper.writeValueAsString(o);
    }

    private long registerAsset(long acquisitionCost, long residualValue, int lifeMonths,
                               LocalDate date) throws Exception {
        var req = new AssetCreateRequest("테스트 노트북", CATEGORY_TANG_EQUIPMENT, DEPT_FIN,
                date, acquisitionCost, residualValue, lifeMonths, null, null);
        MvcResult r = mvc.perform(post("/api/assets")
                .contentType(MediaType.APPLICATION_JSON).content(toJson(req))).andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    private JsonNode fetchAsset(long id) throws Exception {
        MvcResult r = mvc.perform(get("/api/assets/" + id)).andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString()).path("data");
    }

    // =========================================================================
    // 등록
    // =========================================================================

    @Test
    @DisplayName("등록 — 기본값(카테고리) 사용 시 정액법 60개월이 자동 적용되고 assetNo 포맷")
    void register_withCategoryDefaults() throws Exception {
        var req = new AssetCreateRequest("법인 노트북", CATEGORY_TANG_EQUIPMENT, DEPT_FIN,
                LocalDate.of(2026, 1, 15), 2_400_000L, 0L, null, null, null);

        mvc.perform(post("/api/assets")
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(req)))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.assetNo", matchesPattern("^AST-2026-\\d{7}$")))
                .andExpect(jsonPath("$.data.usefulLifeMonths", is(60)))
                .andExpect(jsonPath("$.data.depreciationMethod", is("STRAIGHT_LINE")))
                .andExpect(jsonPath("$.data.bookValueMinor", is(2_400_000)))
                .andExpect(jsonPath("$.data.accumulatedDepreciationMinor", is(0)))
                .andExpect(jsonPath("$.data.status", is("ACTIVE")));
    }

    @Test
    @DisplayName("등록 — 잔존가치가 취득원가 이상이면 COM-001")
    void register_invalidResidual_fails() throws Exception {
        var req = new AssetCreateRequest("이상한 자산", CATEGORY_TANG_EQUIPMENT, DEPT_FIN,
                LocalDate.of(2026, 1, 1), 1_000_000L, 1_000_000L, null, null, null);  // residual == cost

        mvc.perform(post("/api/assets")
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-001")));
    }

    // =========================================================================
    // 처분
    // =========================================================================

    @Test
    @DisplayName("처분 — 매각대금 > 장부가이면 처분이익 계상 (대변: 처분이익)")
    void dispose_withGain() throws Exception {
        // 취득원가 1,000,000 / 잔존 0 / 60개월 → book_value 초기 1,000,000
        long id = registerAsset(1_000_000L, 0L, 60, LocalDate.of(2026, 1, 1));

        var req = new AssetDisposalRequest(LocalDate.of(2026, 4, 10),
                DisposalType.SALE, 1_200_000L, "신품 교체 매각", USER_APPROVER);

        mvc.perform(post("/api/assets/" + id + "/dispose")
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(req)))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.disposalAmountMinor", is(1_200_000)))
                .andExpect(jsonPath("$.data.gainLossMinor", is(200_000)))     // 1.2M - 1.0M
                .andExpect(jsonPath("$.data.gain", is(true)))
                .andExpect(jsonPath("$.data.postedVoucherId", notNullValue()));

        // 자산 상태 DISPOSED
        JsonNode asset = fetchAsset(id);
        if (!asset.path("status").asText().equals("DISPOSED")) {
            throw new AssertionError("자산 상태가 DISPOSED 아님: " + asset.path("status"));
        }
    }

    @Test
    @DisplayName("처분 — 매각대금 < 장부가이면 처분손실 계상 (차변: 처분손실)")
    void dispose_withLoss() throws Exception {
        long id = registerAsset(2_000_000L, 0L, 60, LocalDate.of(2026, 1, 1));

        var req = new AssetDisposalRequest(LocalDate.of(2026, 4, 10),
                DisposalType.SALE, 1_500_000L, "중고 매각", USER_APPROVER);

        mvc.perform(post("/api/assets/" + id + "/dispose")
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(req)))
                .andExpect(jsonPath("$.data.gainLossMinor", is(-500_000)))  // 1.5M - 2.0M
                .andExpect(jsonPath("$.data.gain", is(false)));
    }

    @Test
    @DisplayName("처분 — 이미 처분된 자산은 AST-002")
    void dispose_alreadyDisposed_fails() throws Exception {
        long id = registerAsset(1_000_000L, 0L, 60, LocalDate.of(2026, 1, 1));

        var req = new AssetDisposalRequest(LocalDate.of(2026, 4, 10),
                DisposalType.SALE, 1_000_000L, null, USER_APPROVER);

        // 1회 처분 (성공)
        mvc.perform(post("/api/assets/" + id + "/dispose")
                .contentType(MediaType.APPLICATION_JSON).content(toJson(req)))
                .andExpect(jsonPath("$.success", is(true)));

        // 2회째 (이미 DISPOSED)
        mvc.perform(post("/api/assets/" + id + "/dispose")
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("AST-002")));
    }

    // =========================================================================
    // 조회
    // =========================================================================

    @Test
    @DisplayName("목록 조회 — status 기본값 ACTIVE")
    void list_defaultActive() throws Exception {
        registerAsset(1_000_000L, 0L, 60, LocalDate.of(2026, 1, 1));
        registerAsset(2_000_000L, 0L, 60, LocalDate.of(2026, 1, 1));

        mvc.perform(get("/api/assets"))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(2))));
    }
}
