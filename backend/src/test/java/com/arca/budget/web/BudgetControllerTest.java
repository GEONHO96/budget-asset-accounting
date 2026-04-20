package com.arca.budget.web;

import com.arca.budget.dto.BudgetCreateRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 예산 API 통합 테스트.
 *
 * <p>V2 시드가 제공하는 데이터를 전제:
 * <ul>
 *   <li>department.id=2 (재무회계본부), id=3 (기술본부)</li>
 *   <li>account.id=19 (여비교통비, leaf), id=18 (판매관리비, non-leaf)</li>
 *   <li>fiscal_periods 2026.01 ~ 2026.12 (모두 OPEN)</li>
 * </ul>
 */
@SpringBootTest
@Transactional
@DisplayName("예산 API 통합 테스트")
class BudgetControllerTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc() {
        return MockMvcBuilders.webAppContextSetup(context).build();
    }

    private String toJson(Object o) throws Exception {
        return objectMapper.writeValueAsString(o);
    }

    @Test
    @DisplayName("예산 편성 — 정상 요청이면 CONFIRMED 상태로 저장되고 잔액이 편성액과 같다")
    void create_ok() throws Exception {
        var req = new BudgetCreateRequest(2026, 4, 2L, 19L, 5_000_000L);

        mockMvc().perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.fiscalYear", is(2026)))
                .andExpect(jsonPath("$.data.periodMonth", is(4)))
                .andExpect(jsonPath("$.data.accountCode", is("511101")))
                .andExpect(jsonPath("$.data.initialAmountMinor", is(5_000_000)))
                .andExpect(jsonPath("$.data.adjustedAmountMinor", is(5_000_000)))
                .andExpect(jsonPath("$.data.executedAmountMinor", is(0)))
                .andExpect(jsonPath("$.data.committedAmountMinor", is(0)))
                .andExpect(jsonPath("$.data.availableAmountMinor", is(5_000_000)))
                .andExpect(jsonPath("$.data.status", is("CONFIRMED")));
    }

    @Test
    @DisplayName("예산 편성 — 리프가 아닌 계정(중분류)은 BDG 에러")
    void create_nonLeafAccount_fails() throws Exception {
        var req = new BudgetCreateRequest(2026, 4, 2L, 18L, 1_000_000L);

        mockMvc().perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-001")))
                .andExpect(jsonPath("$.error.message", containsString("리프 계정")));
    }

    @Test
    @DisplayName("예산 편성 — 존재하지 않는 부서면 MST 에러")
    void create_departmentNotFound_fails() throws Exception {
        var req = new BudgetCreateRequest(2026, 4, 9999L, 19L, 1_000_000L);

        mockMvc().perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("MST-001")));
    }

    @Test
    @DisplayName("예산 편성 — 같은 (년,월,부서,계정) 중복이면 거부")
    void create_duplicate_fails() throws Exception {
        var req = new BudgetCreateRequest(2026, 5, 2L, 19L, 3_000_000L);

        // 첫 편성
        mockMvc().perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.success", is(true)));

        // 같은 키로 또 편성
        mockMvc().perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-001")))
                .andExpect(jsonPath("$.error.message", containsString("이미 편성")));
    }

    @Test
    @DisplayName("예산 편성 — 존재하지 않는 회계기간이면 MST-003")
    void create_periodNotFound_fails() throws Exception {
        var req = new BudgetCreateRequest(2099, 4, 2L, 19L, 1_000_000L);

        mockMvc().perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("MST-003")));
    }

    @Test
    @DisplayName("예산 편성 — 금액 음수면 유효성 실패 (COM-001)")
    void create_negativeAmount_fails() throws Exception {
        var req = new BudgetCreateRequest(2026, 4, 2L, 19L, -1L);

        mockMvc().perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-001")));
    }

    @Test
    @DisplayName("예산 목록 조회 — fiscalYear + periodMonth 조합으로 조회")
    void list_byYearMonth_ok() throws Exception {
        // 3개 부서에 동일 월 편성
        mockMvc().perform(post("/api/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new BudgetCreateRequest(2026, 6, 2L, 19L, 1_000_000L))));
        mockMvc().perform(post("/api/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new BudgetCreateRequest(2026, 6, 3L, 19L, 2_000_000L))));
        mockMvc().perform(post("/api/budgets")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new BudgetCreateRequest(2026, 6, 4L, 19L, 3_000_000L))));

        mockMvc().perform(get("/api/budgets")
                        .param("fiscalYear", "2026")
                        .param("periodMonth", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(3)))
                .andExpect(jsonPath("$.data[*].periodMonth", everyItem(is(6))));
    }

    @Test
    @DisplayName("예산 목록 조회 — periodMonth/departmentId 둘 다 없으면 COM-001")
    void list_withoutFilter_fails() throws Exception {
        mockMvc().perform(get("/api/budgets").param("fiscalYear", "2026"))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-001")));
    }
}
