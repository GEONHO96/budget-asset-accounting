package com.arca.expenditure.web;

import com.arca.budget.dto.BudgetCreateRequest;
import com.arca.expenditure.dto.ApprovalRequest;
import com.arca.expenditure.dto.ExpenditureCreateRequest;
import com.arca.expenditure.dto.ExpenditureLineRequest;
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
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 지출결의서 API 통합 테스트.
 *
 * <p>{@link Transactional}로 각 테스트를 트랜잭션으로 감싸 종료 시 롤백 → 테스트 간 격리.
 * MockMvc 호출은 같은 스레드에서 동기 실행되므로 서비스의 {@code @Transactional}이
 * 테스트 트랜잭션에 참여(REQUIRED), 모든 쓰기가 롤백됨.
 *
 * <p>V2 시드 활용:
 * <ul>
 *   <li>dept id=2 (재무회계본부), id=3 (기술본부)</li>
 *   <li>account id=19 (여비교통비, leaf), id=18 (판매관리비, non-leaf)</li>
 *   <li>user id=2 (approver@arca.local, APPROVER), id=3 (user@arca.local, USER)</li>
 * </ul>
 */
@SpringBootTest
@Transactional
@DisplayName("지출결의서 API 통합 테스트")
class ExpenditureControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mvc;

    private static final Long DEPT_FIN = 2L;
    private static final Long ACCOUNT_TRAVEL_LEAF = 19L;        // 여비교통비
    private static final Long ACCOUNT_SALES_MGMT_NONLEAF = 18L; // 판매관리비 (중분류)
    private static final Long USER_APPROVER = 2L;
    private static final Long USER_STAFF = 3L;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    private String toJson(Object o) throws Exception {
        return objectMapper.writeValueAsString(o);
    }

    /** 편의 — 예산 편성. */
    private void createBudget(int year, int month, long deptId, long accountId, long amount) throws Exception {
        mvc.perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new BudgetCreateRequest(year, month, deptId, accountId, amount))))
                .andExpect(jsonPath("$.success", is(true)));
    }

    /** 편의 — 지출결의서 생성 후 id 반환. */
    private long createExpenditure(LocalDate dueDate, long deptId, long accountId, long amount) throws Exception {
        var req = new ExpenditureCreateRequest(
                "출장 경비", deptId, USER_STAFF, null, dueDate,
                List.of(new ExpenditureLineRequest(accountId, null, amount, "부산 출장")));
        MvcResult result = mvc.perform(post("/api/expenditures")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.success", is(true)))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("id").asLong();
    }

    /** 편의 — 예산 단건 조회. */
    private JsonNode fetchBudget(int year, int month, long deptId) throws Exception {
        MvcResult r = mvc.perform(get("/api/budgets")
                        .param("fiscalYear", String.valueOf(year))
                        .param("periodMonth", String.valueOf(month)))
                .andReturn();
        JsonNode arr = objectMapper.readTree(r.getResponse().getContentAsString()).path("data");
        for (JsonNode b : arr) {
            if (b.path("departmentId").asLong() == deptId) return b;
        }
        throw new AssertionError("예산을 찾을 수 없음: dept=" + deptId);
    }

    // =========================================================================
    // 기안 (create)
    // =========================================================================

    @Test
    @DisplayName("기안 — 정상 요청이면 DRAFT 상태로 생성되고 docNo가 EXP-yyyy-xxxxxxx 포맷")
    void create_ok() throws Exception {
        var req = new ExpenditureCreateRequest(
                "서울-부산 출장 교통비", DEPT_FIN, USER_STAFF, null, LocalDate.of(2026, 4, 15),
                List.of(new ExpenditureLineRequest(ACCOUNT_TRAVEL_LEAF, null, 130_000L, "KTX 왕복")));

        mvc.perform(post("/api/expenditures")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("DRAFT")))
                .andExpect(jsonPath("$.data.docNo", matchesPattern("^EXP-2026-\\d{7}$")))
                .andExpect(jsonPath("$.data.totalAmountMinor", is(130_000)))
                .andExpect(jsonPath("$.data.lines", hasSize(1)))
                .andExpect(jsonPath("$.data.lines[0].accountCode", is("511101")));
    }

    @Test
    @DisplayName("기안 — 빈 라인 리스트는 COM-001")
    void create_emptyLines_fails() throws Exception {
        var req = new ExpenditureCreateRequest(
                "빈 결의서", DEPT_FIN, USER_STAFF, null, null, List.of());

        mvc.perform(post("/api/expenditures")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-001")));
    }

    @Test
    @DisplayName("기안 — 중분류(non-leaf) 계정 라인은 COM-001")
    void create_nonLeafAccount_fails() throws Exception {
        var req = new ExpenditureCreateRequest(
                "잘못된 계정", DEPT_FIN, USER_STAFF, null, null,
                List.of(new ExpenditureLineRequest(ACCOUNT_SALES_MGMT_NONLEAF, null, 100_000L, null)));

        mvc.perform(post("/api/expenditures")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-001")))
                .andExpect(jsonPath("$.error.message", containsString("리프 계정")));
    }

    // =========================================================================
    // 상태 전이 (submit / approve / reject / cancel)
    // =========================================================================

    @Test
    @DisplayName("상신 — DRAFT → PENDING (예산 존재 확인)")
    void submit_ok() throws Exception {
        createBudget(2026, 4, DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 5_000_000L);
        long id = createExpenditure(LocalDate.of(2026, 4, 15), DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 130_000L);

        mvc.perform(post("/api/expenditures/" + id + "/submit"))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("PENDING")))
                .andExpect(jsonPath("$.data.submittedAt", notNullValue()));
    }

    @Test
    @DisplayName("상신 — 예산이 편성되지 않은 계정이면 BDG-001")
    void submit_noBudget_fails() throws Exception {
        // 예산 편성 없이 지출결의만 만든 뒤 상신 시도
        long id = createExpenditure(LocalDate.of(2026, 4, 15), DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 130_000L);

        mvc.perform(post("/api/expenditures/" + id + "/submit"))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("BDG-001")));
    }

    @Test
    @DisplayName("승인 — PENDING → APPROVED + 예산 committed 증가")
    void approve_ok_commitsBudget() throws Exception {
        createBudget(2026, 4, DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 5_000_000L);
        long id = createExpenditure(LocalDate.of(2026, 4, 15), DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 130_000L);
        mvc.perform(post("/api/expenditures/" + id + "/submit"));

        mvc.perform(post("/api/expenditures/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ApprovalRequest(USER_APPROVER, "승인합니다"))))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("APPROVED")));

        // 예산 committed = 130,000 / available = 5,000,000 - 130,000
        JsonNode b = fetchBudget(2026, 4, DEPT_FIN);
        assertThat_(b.path("committedAmountMinor").asLong(), "committed", 130_000L);
        assertThat_(b.path("availableAmountMinor").asLong(), "available", 4_870_000L);
    }

    @Test
    @DisplayName("승인 — 예산 잔액이 부족하면 BDG-002, 예산은 선점되지 않음")
    void approve_insufficientBudget_fails() throws Exception {
        createBudget(2026, 4, DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 100_000L);  // 예산 10만원만
        long id = createExpenditure(LocalDate.of(2026, 4, 15), DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 130_000L);
        mvc.perform(post("/api/expenditures/" + id + "/submit"));

        mvc.perform(post("/api/expenditures/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ApprovalRequest(USER_APPROVER, null))))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("BDG-002")));

        // 예산이 선점되지 않은 것이 핵심 불변조건. (Expenditure 상태는 Hibernate 1차 캐시 때문에
        // 같은 트랜잭션 내에선 in-memory 값이 보일 수 있지만, 커밋되는 쪽인 Budget은 변경 없음.)
        JsonNode b = fetchBudget(2026, 4, DEPT_FIN);
        assertThat_(b.path("committedAmountMinor").asLong(), "committed", 0L);
        assertThat_(b.path("availableAmountMinor").asLong(), "available", 100_000L);
    }

    @Test
    @DisplayName("승인 — 결재 권한이 없는 USER 역할이면 COM-003")
    void approve_byStaff_fails() throws Exception {
        createBudget(2026, 4, DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 5_000_000L);
        long id = createExpenditure(LocalDate.of(2026, 4, 15), DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 130_000L);
        mvc.perform(post("/api/expenditures/" + id + "/submit"));

        mvc.perform(post("/api/expenditures/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ApprovalRequest(USER_STAFF, null))))  // 일반 사용자
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-003")));
    }

    @Test
    @DisplayName("반려 — PENDING → REJECTED, 예산 변화 없음")
    void reject_ok_noCommit() throws Exception {
        createBudget(2026, 4, DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 5_000_000L);
        long id = createExpenditure(LocalDate.of(2026, 4, 15), DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 130_000L);
        mvc.perform(post("/api/expenditures/" + id + "/submit"));

        mvc.perform(post("/api/expenditures/" + id + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ApprovalRequest(USER_APPROVER, "지출 목적 불분명"))))
                .andExpect(jsonPath("$.data.status", is("REJECTED")));

        JsonNode b = fetchBudget(2026, 4, DEPT_FIN);
        assertThat_(b.path("committedAmountMinor").asLong(), "committed", 0L);
    }

    @Test
    @DisplayName("취소 — APPROVED 이후 취소 시 선점 예산이 복원됨")
    void cancel_afterApproved_releasesCommit() throws Exception {
        createBudget(2026, 4, DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 5_000_000L);
        long id = createExpenditure(LocalDate.of(2026, 4, 15), DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 130_000L);
        mvc.perform(post("/api/expenditures/" + id + "/submit"));
        mvc.perform(post("/api/expenditures/" + id + "/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new ApprovalRequest(USER_APPROVER, null))));

        // 승인 직후 committed = 130,000
        assertThat_(fetchBudget(2026, 4, DEPT_FIN).path("committedAmountMinor").asLong(), "pre-cancel", 130_000L);

        mvc.perform(post("/api/expenditures/" + id + "/cancel"))
                .andExpect(jsonPath("$.data.status", is("CANCELED")));

        // 취소 후 committed = 0 (복원됨)
        assertThat_(fetchBudget(2026, 4, DEPT_FIN).path("committedAmountMinor").asLong(), "post-cancel", 0L);
    }

    @Test
    @DisplayName("상태 전이 위반 — DRAFT에서 승인 시도는 COM-001")
    void approve_fromDraft_fails() throws Exception {
        createBudget(2026, 4, DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 5_000_000L);
        long id = createExpenditure(LocalDate.of(2026, 4, 15), DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 130_000L);

        mvc.perform(post("/api/expenditures/" + id + "/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ApprovalRequest(USER_APPROVER, null))))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-001")));
    }

    // =========================================================================
    // 조회
    // =========================================================================

    @Test
    @DisplayName("목록 조회 — drafterId 기준으로 본인 기안 건 반환")
    void list_byDrafter_ok() throws Exception {
        createBudget(2026, 4, DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 5_000_000L);
        createExpenditure(LocalDate.of(2026, 4, 10), DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 50_000L);
        createExpenditure(LocalDate.of(2026, 4, 20), DEPT_FIN, ACCOUNT_TRAVEL_LEAF, 80_000L);

        mvc.perform(get("/api/expenditures").param("drafterId", String.valueOf(USER_STAFF)))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(2)));
    }

    // --- helper ---
    private static void assertThat_(long actual, String label, long expected) {
        if (actual != expected) {
            throw new AssertionError("%s: 기대=%d, 실제=%d".formatted(label, expected, actual));
        }
    }
}
