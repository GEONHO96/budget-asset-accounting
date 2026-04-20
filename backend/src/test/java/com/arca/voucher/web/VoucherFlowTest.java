package com.arca.voucher.web;

import com.arca.budget.dto.BudgetCreateRequest;
import com.arca.expenditure.dto.ApprovalRequest;
import com.arca.expenditure.dto.ExpenditureCreateRequest;
import com.arca.expenditure.dto.ExpenditureLineRequest;
import com.arca.voucher.dto.PostExpenditureRequest;
import com.arca.voucher.dto.ReverseRequest;
import com.arca.voucher.dto.VoucherCreateRequest;
import com.arca.voucher.dto.VoucherLineRequest;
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
 * 전표(Voucher) 도메인 통합 테스트. M3(Budget) + M4(Expenditure) + M5(Voucher) 전체 플로우를 커버.
 */
@SpringBootTest
@Transactional
@DisplayName("전표 도메인 통합 테스트")
class VoucherFlowTest {

    @Autowired private WebApplicationContext context;
    @Autowired private ObjectMapper objectMapper;

    private MockMvc mvc;

    private static final Long DEPT_FIN = 2L;
    private static final Long ACCOUNT_TRAVEL = 19L;           // 여비교통비 (leaf, 비용)
    private static final Long ACCOUNT_BANK = 4L;              // 보통예금 (leaf, 자산)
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

    /** 예산 편성 + 기안 + 상신 + 승인 → 전기 직전 상태까지 만든 뒤 expenditure id 반환. */
    private long seedApprovedExpenditure(LocalDate dueDate, long deptId, long accountId,
                                          long budgetAmount, long expAmount) throws Exception {
        // 예산 편성
        mvc.perform(post("/api/budgets").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new BudgetCreateRequest(dueDate.getYear(), dueDate.getMonthValue(),
                        deptId, accountId, budgetAmount))));

        // 기안
        var req = new ExpenditureCreateRequest("출장비", deptId, USER_STAFF, null, dueDate,
                List.of(new ExpenditureLineRequest(accountId, null, expAmount, "테스트")));
        MvcResult r = mvc.perform(post("/api/expenditures")
                .contentType(MediaType.APPLICATION_JSON).content(toJson(req))).andReturn();
        long id = objectMapper.readTree(r.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 상신
        mvc.perform(post("/api/expenditures/" + id + "/submit"));

        // 승인
        mvc.perform(post("/api/expenditures/" + id + "/approve")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new ApprovalRequest(USER_APPROVER, null))));
        return id;
    }

    private JsonNode fetchBudget(int year, int month, long deptId) throws Exception {
        MvcResult r = mvc.perform(get("/api/budgets")
                .param("fiscalYear", String.valueOf(year))
                .param("periodMonth", String.valueOf(month))).andReturn();
        for (JsonNode b : objectMapper.readTree(r.getResponse().getContentAsString()).path("data")) {
            if (b.path("departmentId").asLong() == deptId) return b;
        }
        throw new AssertionError("예산을 찾을 수 없음: dept=" + deptId);
    }

    // =========================================================================
    // 전기 (Post)
    // =========================================================================

    @Test
    @DisplayName("전기 — APPROVED 결의서를 전기하면 복식부기 전표가 생성되고 예산 committed→executed")
    void post_ok_createsBalancedVoucher() throws Exception {
        long expId = seedApprovedExpenditure(LocalDate.of(2026, 4, 15),
                DEPT_FIN, ACCOUNT_TRAVEL, 5_000_000L, 130_000L);

        mvc.perform(post("/api/expenditures/" + expId + "/post")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new PostExpenditureRequest(USER_APPROVER))))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.voucherNo", matchesPattern("^VCH-202604-\\d{7}$")))
                .andExpect(jsonPath("$.data.status", is("POSTED")))
                .andExpect(jsonPath("$.data.sourceType", is("EXPENDITURE")))
                .andExpect(jsonPath("$.data.sourceId", is((int) expId)))
                // 복식부기: 차변 합 = 대변 합 = 130,000
                .andExpect(jsonPath("$.data.totalDebitMinor", is(130_000)))
                .andExpect(jsonPath("$.data.totalCreditMinor", is(130_000)))
                // 라인: 1건의 비용(차변) + 1건의 보통예금(대변)
                .andExpect(jsonPath("$.data.lines", hasSize(2)))
                .andExpect(jsonPath("$.data.lines[0].accountCode", is("511101")))
                .andExpect(jsonPath("$.data.lines[0].debitMinor", is(130_000)))
                .andExpect(jsonPath("$.data.lines[0].creditMinor", is(0)))
                .andExpect(jsonPath("$.data.lines[1].accountCode", is("110200")))
                .andExpect(jsonPath("$.data.lines[1].debitMinor", is(0)))
                .andExpect(jsonPath("$.data.lines[1].creditMinor", is(130_000)));

        // 지출결의서: APPROVED → EXECUTED, posted_voucher_id 연결
        mvc.perform(get("/api/expenditures/" + expId))
                .andExpect(jsonPath("$.data.status", is("EXECUTED")))
                .andExpect(jsonPath("$.data.postedVoucherId", notNullValue()));

        // 예산: committed 0, executed 130,000
        JsonNode b = fetchBudget(2026, 4, DEPT_FIN);
        assertEq(b.path("committedAmountMinor").asLong(), "committed", 0L);
        assertEq(b.path("executedAmountMinor").asLong(), "executed", 130_000L);
        assertEq(b.path("availableAmountMinor").asLong(), "available", 4_870_000L);
    }

    @Test
    @DisplayName("전기 — APPROVED가 아닌 결의서는 EXP-002")
    void post_nonApproved_fails() throws Exception {
        // 예산 + 기안만 (상신/승인 안 함 → DRAFT)
        mvc.perform(post("/api/budgets").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new BudgetCreateRequest(2026, 4, DEPT_FIN, ACCOUNT_TRAVEL, 5_000_000L))));
        var req = new ExpenditureCreateRequest("test", DEPT_FIN, USER_STAFF, null,
                LocalDate.of(2026, 4, 10),
                List.of(new ExpenditureLineRequest(ACCOUNT_TRAVEL, null, 100_000L, null)));
        MvcResult r = mvc.perform(post("/api/expenditures")
                .contentType(MediaType.APPLICATION_JSON).content(toJson(req))).andReturn();
        long id = objectMapper.readTree(r.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mvc.perform(post("/api/expenditures/" + id + "/post")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new PostExpenditureRequest(USER_APPROVER))))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("EXP-002")));
    }

    // =========================================================================
    // 수기 전표
    // =========================================================================

    @Test
    @DisplayName("수기 전표 — 차대변 일치하면 POSTED 상태로 생성")
    void manual_balanced_ok() throws Exception {
        var req = new VoucherCreateRequest(
                LocalDate.of(2026, 4, 1), "월세 지급",
                List.of(
                        // 차변: 판관비 리프 계정 (여비교통비로 대체 — 월세 계정 미시드라)
                        new VoucherLineRequest(ACCOUNT_TRAVEL, DEPT_FIN, 500_000L, 0L, "월세"),
                        // 대변: 보통예금
                        new VoucherLineRequest(ACCOUNT_BANK, DEPT_FIN, 0L, 500_000L, "계좌 인출")
                ),
                USER_APPROVER);

        mvc.perform(post("/api/vouchers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("POSTED")))
                .andExpect(jsonPath("$.data.sourceType", is("MANUAL")))
                .andExpect(jsonPath("$.data.totalDebitMinor", is(500_000)))
                .andExpect(jsonPath("$.data.totalCreditMinor", is(500_000)));
    }

    @Test
    @DisplayName("수기 전표 — 차·대변 합계 불일치면 VCH-002")
    void manual_unbalanced_fails() throws Exception {
        var req = new VoucherCreateRequest(
                LocalDate.of(2026, 4, 1), "잘못된 전표",
                List.of(
                        new VoucherLineRequest(ACCOUNT_TRAVEL, null, 100_000L, 0L, "d"),
                        new VoucherLineRequest(ACCOUNT_BANK, null, 0L, 80_000L, "c")  // 20,000 부족
                ),
                USER_APPROVER);

        mvc.perform(post("/api/vouchers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("VCH-002")));
    }

    @Test
    @DisplayName("수기 전표 — 한 라인에 차변·대변 동시 입력이면 COM-001")
    void manual_debitAndCreditOnSameLine_fails() throws Exception {
        var req = new VoucherCreateRequest(
                LocalDate.of(2026, 4, 1), "잘못된 라인",
                List.of(
                        // 둘 다 양수 — XOR 위반
                        new VoucherLineRequest(ACCOUNT_TRAVEL, null, 100_000L, 100_000L, null),
                        new VoucherLineRequest(ACCOUNT_BANK, null, 0L, 100_000L, null)
                ),
                USER_APPROVER);

        mvc.perform(post("/api/vouchers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("COM-001")));
    }

    @Test
    @DisplayName("수기 전표 — 중분류(non-leaf) 계정이면 COM-001")
    void manual_nonLeafAccount_fails() throws Exception {
        var req = new VoucherCreateRequest(
                LocalDate.of(2026, 4, 1), "잘못된 계정",
                List.of(
                        new VoucherLineRequest(ACCOUNT_SALES_MGMT_NONLEAF, null, 10_000L, 0L, null),
                        new VoucherLineRequest(ACCOUNT_BANK, null, 0L, 10_000L, null)
                ),
                USER_APPROVER);

        mvc.perform(post("/api/vouchers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(req)))
                .andExpect(jsonPath("$.error.code", is("COM-001")));
    }

    // =========================================================================
    // 역분개
    // =========================================================================

    @Test
    @DisplayName("역분개 — 원본 REVERSED, 새 전표 POSTED(차대변 반전), 예산 executed 해제")
    void reverse_ok() throws Exception {
        // 전기까지 수행
        long expId = seedApprovedExpenditure(LocalDate.of(2026, 4, 15),
                DEPT_FIN, ACCOUNT_TRAVEL, 5_000_000L, 130_000L);
        MvcResult r = mvc.perform(post("/api/expenditures/" + expId + "/post")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new PostExpenditureRequest(USER_APPROVER)))).andReturn();
        long voucherId = objectMapper.readTree(r.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 전기 후 executed = 130,000 확인
        assertEq(fetchBudget(2026, 4, DEPT_FIN).path("executedAmountMinor").asLong(),
                "pre-reverse executed", 130_000L);

        // 역분개
        mvc.perform(post("/api/vouchers/" + voucherId + "/reverse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReverseRequest(USER_APPROVER, "오기입"))))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("POSTED")))
                .andExpect(jsonPath("$.data.reversesVoucherId", is((int) voucherId)))
                // 차대변이 반전됨
                .andExpect(jsonPath("$.data.lines[0].accountCode", is("511101")))
                .andExpect(jsonPath("$.data.lines[0].debitMinor", is(0)))
                .andExpect(jsonPath("$.data.lines[0].creditMinor", is(130_000)))
                .andExpect(jsonPath("$.data.lines[1].accountCode", is("110200")))
                .andExpect(jsonPath("$.data.lines[1].debitMinor", is(130_000)))
                .andExpect(jsonPath("$.data.lines[1].creditMinor", is(0)));

        // 원본 전표 REVERSED
        mvc.perform(get("/api/vouchers/" + voucherId))
                .andExpect(jsonPath("$.data.status", is("REVERSED")))
                .andExpect(jsonPath("$.data.reversedByVoucherId", notNullValue()));

        // 예산: executed → 0 (해제)
        assertEq(fetchBudget(2026, 4, DEPT_FIN).path("executedAmountMinor").asLong(),
                "post-reverse executed", 0L);
        assertEq(fetchBudget(2026, 4, DEPT_FIN).path("availableAmountMinor").asLong(),
                "post-reverse available", 5_000_000L);
    }

    @Test
    @DisplayName("역분개 — 이미 REVERSED 된 전표는 VCH-003")
    void reverse_twice_fails() throws Exception {
        long expId = seedApprovedExpenditure(LocalDate.of(2026, 4, 15),
                DEPT_FIN, ACCOUNT_TRAVEL, 5_000_000L, 130_000L);
        MvcResult r = mvc.perform(post("/api/expenditures/" + expId + "/post")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new PostExpenditureRequest(USER_APPROVER)))).andReturn();
        long voucherId = objectMapper.readTree(r.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 1회 역분개 (성공)
        mvc.perform(post("/api/vouchers/" + voucherId + "/reverse")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new ReverseRequest(USER_APPROVER, "first"))));

        // 2회째 — 이미 REVERSED 상태라 실패
        mvc.perform(post("/api/vouchers/" + voucherId + "/reverse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new ReverseRequest(USER_APPROVER, "second"))))
                .andExpect(jsonPath("$.success", is(false)))
                .andExpect(jsonPath("$.error.code", is("VCH-003")));
    }

    // =========================================================================
    // 조회
    // =========================================================================

    @Test
    @DisplayName("기간별 전표 조회 — periodId로 필터")
    void findByPeriod_ok() throws Exception {
        // 2026-04 전기 1건
        long expId = seedApprovedExpenditure(LocalDate.of(2026, 4, 15),
                DEPT_FIN, ACCOUNT_TRAVEL, 5_000_000L, 130_000L);
        mvc.perform(post("/api/expenditures/" + expId + "/post")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(new PostExpenditureRequest(USER_APPROVER))));

        // 2026-04 = period id 4 (V2 시드 기준)
        mvc.perform(get("/api/vouchers").param("periodId", "4"))
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))));
    }

    // --- helper ---
    private static void assertEq(long actual, String label, long expected) {
        if (actual != expected) {
            throw new AssertionError("%s: 기대=%d, 실제=%d".formatted(label, expected, actual));
        }
    }
}
