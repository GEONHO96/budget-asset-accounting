<div class="cover">

<div class="cover-eyebrow">금융회계 도메인 포트폴리오 · Technical Case Study</div>

<h1 class="cover-title">Arca</h1>

<div class="cover-rule"></div>

<div class="cover-subtitle">
예산 · 집행 · 전표 · 감가상각 · 월마감 · 연결산까지<br/>
금융회계 전 주기를 <strong>1원 오차 없이</strong> 구현한 사이드 프로젝트
</div>

<div class="cover-ref">카카오뱅크 회계자금개발팀 채용공고 <strong>#251496</strong> 참고 설계</div>

<div class="cover-meta">
<div class="meta-row"><span class="meta-label">GitHub</span><span class="meta-value">github.com/GEONHO96/arca</span></div>
<div class="meta-row"><span class="meta-label">CI 상태</span><span class="meta-value">main 브랜치 초록불 · Backend 58 tests · Frontend 타입체크·빌드</span></div>
<div class="meta-row"><span class="meta-label">Stack</span><span class="meta-value">Java 21 · Spring Boot 3.3 · Spring Batch · Spring Security (JWT) · Vue 3 · TypeScript · GitHub Actions</span></div>
<div class="meta-row"><span class="meta-label">작성</span><span class="meta-value">2026-04</span></div>
</div>

</div>

## 목차

1. [Executive Summary](#1-executive-summary)
2. [문제 정의 — 채용공고에서 출발하기](#2-문제-정의--채용공고에서-출발하기)
3. [M1. ERD 설계 — 7가지 핵심 원칙](#3-m1-erd-설계--7가지-핵심-원칙)
4. [M3–M4. 예산·지출 워크플로우와 `committed` 선점](#4-m3m4-예산지출-워크플로우와-committed-선점)
5. [M5. 복식부기 전표와 3중 방어](#5-m5-복식부기-전표와-3중-방어)
6. [M6. Spring Batch — Chunk 기반 월 감가상각](#6-m6-spring-batch--chunk-기반-월-감가상각)
7. [M7·M11. Spring Batch — Tasklet 기반 월마감 · 연결산](#7-m7m11-spring-batch--tasklet-기반-월마감--연결산)
8. [M8 + 메서드 레벨 권한 — JWT · `@PreAuthorize`](#8-m8--메서드-레벨-권한--jwt--preauthorize)
9. [M9–M10. 프론트엔드와 CI](#9-m9m10-프론트엔드와-ci)
10. [실전 트러블슈팅 — CI가 잡아낸 버그들](#10-실전-트러블슈팅--ci가-잡아낸-버그들)
11. [회고 — 배운 점과 남은 과제](#11-회고--배운-점과-남은-과제)
12. [부록 — API 카탈로그 · 커밋 히스토리](#12-부록--api-카탈로그--커밋-히스토리)

<div class="page-break"></div>

## 1. Executive Summary

### 1.1 무엇을 만들었나

**편성된 예산이 지출결의·결재·전기·감가상각·월마감·연결산을 거쳐 시산표에 반영되는 금융회계 전 주기**를 구현한 Spring Boot 모놀리스. Vue 3 + TypeScript 프론트엔드와 GitHub Actions CI까지 갖춤.

```
편성  →  집행  →  승인  →  전기  →  상각  →  월마감  →  연결산
 M3     M4     M4     M5     M6     M7        M11
                       │              │        │
                   복식부기        시산표    수익·비용 상쇄
                   역분개        스냅샷     이익잉여금 대체
                                          모든 월 LOCKED
```

### 1.2 한눈에 보는 지표

<div class="kpi-grid">

<div class="kpi-card highlight">
<div class="label">Backend Tests</div>
<div class="value">58 / 58</div>
<div class="note">모두 통과 · CI 초록불</div>
</div>

<div class="kpi-card">
<div class="label">Spring Batch Jobs</div>
<div class="value">3</div>
<div class="note">chunk 1 · tasklet 2</div>
</div>

<div class="kpi-card">
<div class="label">ERD Tables</div>
<div class="value">17</div>
<div class="note">Flyway V1~V5</div>
</div>

<div class="kpi-card">
<div class="label">Commits</div>
<div class="value">19</div>
<div class="note">도메인 중심 히스토리</div>
</div>

<div class="kpi-card">
<div class="label">Domains</div>
<div class="value">6</div>
<div class="note">budget · expenditure · voucher · asset · closing · auth</div>
</div>

<div class="kpi-card">
<div class="label">Frontend Views</div>
<div class="value">6</div>
<div class="note">Vue 3 + TypeScript</div>
</div>

</div>

### 1.3 채용공고 요구사항 매칭

| 요구사항 | 구현 |
|---|---|
| Java · Spring Boot · Oracle/MySQL | Java 21 · Spring Boot 3.3.5 · Oracle XE 프로파일 |
| RESTful API 설계 | 공통 응답 규약 + ErrorCode 도메인 프리픽스 (COM/USR/MST/BDG/EXP/AST/VCH) |
| RDBMS 설계 · SQL 작성 | 17 테이블 ERD + Flyway 5개 + JPQL 집계 쿼리 |
| Spring Batch 대용량 처리 | **chunk(감가상각) + tasklet(월마감·연결산) 2패턴 모두 구현** |
| 결산/마감 · 데이터 정합성 | CHECK 제약 + 상태 머신 + 배치 멱등성 + 1원 오차 불용 |
| 도메인 지식을 빠르게 학습 | 예산·집행·자산·**월마감·연결산**까지 구현 |
| Vue.js · TypeScript | Vue 3 + TS + Pinia + Vue Router + axios 인터셉터 |
| Git · CI/CD | 19 커밋 · GitHub Actions 파이프라인 초록불 |

<div class="callout">
<div class="callout-title">핵심 설계 철학</div>

**"1원의 오차도 허용하지 않는다"** — 이 한 줄이 모든 기술적 선택을 관통한다.
금액은 `BIGINT` 정수로만 저장, 복식부기 `SUM(debit)=SUM(credit)`을 DB CHECK 제약으로 스키마에 박고, 감사추적을 위해 하드 삭제 금지(역분개로 대체), 기간 잠금(`OPEN→CLOSED→LOCKED`) 전이를 엔티티가 소유.

</div>

### 1.4 핵심 설계 철학

> **"1원의 오차도 허용하지 않는다"**

이 한 줄이 모든 기술적 선택을 관통한다.

- 금액은 **`BIGINT` 정수**로만 저장 — `DECIMAL`은 언어·드라이버마다 반올림이 미묘하게 다름
- 복식부기 `SUM(debit) = SUM(credit)` 는 **DB CHECK 제약**으로 스키마에 박음
- 감사추적을 위해 **하드 삭제 금지** — 잘못된 전표는 역분개 전표로 상쇄
- 기간 잠금(`OPEN → CLOSED → LOCKED`) 전이를 엔티티가 소유

<div class="page-break"></div>

## 2. 문제 정의 — 채용공고에서 출발하기

### 2.1 공고가 말하는 것

> 카카오뱅크 회계자금개발팀은 예산, 집행, 자산 관리 등 은행의 모든 재무 활동이 정확하게 기록되고 처리되도록 하는 기술의 기반을 만드는 팀입니다. 회계 도메인은 **1원의 오차도 허용하지 않는 정확성**이 요구되는 동시에, 복잡한 비즈니스 규칙을 코드로 명확히 표현해야 하는 기술적 도전도 큰 영역입니다.

공고를 분해해 보면 세 가지 축이 나온다:

1. **도메인** — 예산·집행·유형/무형 자산
2. **기술** — Spring Boot · Spring Batch · Oracle · RESTful API
3. **품질** — 1원 오차 불용 · 결산·마감 정합성 · 성능 튜닝

### 2.2 회계 도메인의 고유 제약

일반 CRUD 시스템과 근본적으로 다른 지점:

| 제약 | 의미 | 구현 전략 |
|---|---|---|
| 모든 거래는 균형 | `SUM(debit) = SUM(credit)` | DB CHECK + 애플리케이션 2중 검증 |
| 감사추적 필수 | 누가 언제 왜 변경했는지 전부 남아야 함 | 하드삭제 금지 · 역분개 · 모든 테이블 감사 컬럼 |
| 기간 마감 개념 | 확정된 기간은 수정 불가 | `FiscalPeriod.status` 상태 머신 |
| 1원 오차 없음 | 반올림·부동소수점 버그 금지 | `BIGINT` 원 단위 정수 저장 |

### 2.3 프로젝트 목표

"채용공고의 업무 설명과 실제로 매칭되는 시스템을 만들자." 구체적으로:

- 공고에 적힌 **"예산·집행·유형/무형자산 관리"** 세 영역 모두 돌아가게
- 우대사항 **"Spring Batch를 활용한 배치 시스템"** 을 실제 업무 시나리오(월 감가상각·월마감·연결산)에 적용
- 우대사항 **"결산/마감, 데이터 정합성"** 을 스키마·엔티티·배치 3층에서 방어
- 우대사항 **"Vue.js, TypeScript"** 로 실제 조작 가능한 UI까지

### 2.4 범위 설정 — 무엇을 안 하기로 했나

모든 걸 하려다 아무것도 제대로 못 하는 걸 피하기 위해 의도적으로 제외한 것들:

- ❌ **다통화** — 원화 전용. `BIGINT = minor unit(원)` 단순화
- ❌ **부가세·세금 계산** — 회계 처리는 포함하되 세무 신고 로직은 제외
- ❌ **외화환산손익** — 위와 같은 이유
- ❌ **결재선 자동 배정** — 단일 승인자 모델로 단순화
- ❌ **원가 배부(cost allocation)** — 부서별 집계까지만
- ❌ **MSA 분리** — 모놀리스지만 도메인 경계는 패키지로 명확히

<div class="page-break"></div>

## 3. M1. ERD 설계 — 7가지 핵심 원칙

### 3.1 왜 ERD를 먼저 그렸나

회계 시스템은 한 번 전표가 쌓이기 시작하면 스키마를 바꾸기가 사실상 불가능하다. 기록된 분개의 해석이 달라져 시산표가 틀어지기 때문. 그래서 **코드보다 ERD가 먼저** 왔다.

### 3.2 17개 테이블 구성

```
공통 마스터
  users, departments, accounts (자기참조 트리), fiscal_periods, vendors

도메인 테이블
  budgets, budget_adjustments
  expenditures, expenditure_lines, expenditure_approvals
  asset_categories, assets, depreciation_entries, asset_disposals
  vouchers, voucher_lines, trial_balance_snapshots
```

### 3.3 7가지 핵심 원칙

<div class="principles">

<div class="principle">
<div class="principle-num">01</div>
<div class="principle-body">
<div class="principle-title">금액은 <code>BIGINT</code>(원 단위 정수)로 저장</div>
<p><code>DECIMAL</code>/<code>NUMBER</code>는 DB·언어·드라이버마다 반올림 규칙이 미묘하게 달라 <strong>1원 차이</strong>가 발생할 수 있다. 정수는 그런 문제가 없다. 원화 전용이므로 minor unit = 1원.</p>
</div>
</div>

<div class="principle">
<div class="principle-num">02</div>
<div class="principle-body">
<div class="principle-title">복식부기를 스키마로 강제</div>
<p>라인 단위 <code>debit XOR credit</code> CHECK, 전표 단위 <code>total_debit = total_credit</code> CHECK. 애플리케이션 버그가 있어도 DB가 <strong>마지막 방어선</strong>이 된다.</p>
</div>
</div>

<div class="principle">
<div class="principle-num">03</div>
<div class="principle-body">
<div class="principle-title">하드 삭제 금지 — 역분개로만 취소</div>
<p>잘못된 전표는 <strong>반대 분개</strong> 전표를 만들어 상쇄. 원본은 <code>REVERSED</code>, 역분개 전표는 <code>POSTED</code>. 양방향 링크로 감사추적.</p>
</div>
</div>

<div class="principle">
<div class="principle-num">04</div>
<div class="principle-body">
<div class="principle-title">회계기간 잠금 <code>OPEN → CLOSED → LOCKED</code></div>
<p>CLOSED 는 월마감 배치 완료, LOCKED 는 연결산 완료. 엔티티 레벨에서 거부: <code>Voucher.post()</code> 가 <code>if (!period.isOpen()) throw</code>.</p>
</div>
</div>

<div class="principle">
<div class="principle-num">05</div>
<div class="principle-body">
<div class="principle-title">감사 컬럼 4종 공통</div>
<p><code>created_at / by · updated_at / by</code> 를 <code>BaseEntity</code> 로 모든 테이블에 자동 주입. <code>AuditorAware</code> 는 SecurityContext → SYSTEM(0L) 순 fallback.</p>
</div>
</div>

<div class="principle">
<div class="principle-num">06</div>
<div class="principle-body">
<div class="principle-title">Surrogate PK + Business Key 병행</div>
<p>PK 는 <code>BIGINT IDENTITY</code>, 업무용 고유키는 <code>code</code> 컬럼 + <code>UNIQUE</code>. 코드 체계가 리팩터링되어도 FK 가 무너지지 않음.</p>
</div>
</div>

<div class="principle">
<div class="principle-num">07</div>
<div class="principle-body">
<div class="principle-title"><code>status</code> ENUM 만으로 soft delete</div>
<p><code>is_deleted BOOLEAN</code> 이중 상태를 두지 않음 — 반드시 틀어진다. 상태는 <code>status ENUM</code> 하나로 수렴, 필터링은 뷰·쿼리로 캡슐화.</p>
</div>
</div>

</div>

<div class="page-break"></div>

### 3.4 스키마 코드 레퍼런스

**금액 저장**

```sql
amount_minor  BIGINT  NOT NULL
```

**복식부기 CHECK 제약 (V1 마이그레이션)**

```sql
-- voucher_lines: 한 라인은 차변 XOR 대변
CONSTRAINT ck_vline_debit_xor_credit CHECK (
    (debit_minor > 0 AND credit_minor = 0) OR
    (debit_minor = 0 AND credit_minor > 0)
)

-- vouchers: 전표 단위 차변=대변
CONSTRAINT ck_vch_balanced CHECK (
    total_debit_minor = total_credit_minor
)
```

**감사 컬럼 BaseEntity**

```java
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {
    @CreatedDate    LocalDateTime createdAt;
    @CreatedBy      Long createdBy;
    @LastModifiedDate LocalDateTime updatedAt;
    @LastModifiedBy   Long updatedBy;
}
```

<div class="page-break"></div>

## 4. M3–M4. 예산·지출 워크플로우와 `committed` 선점

### 4.1 상태 머신

```
[1] 예산 편성       budgets (adjusted=5,000,000, committed=0, executed=0, available=5,000,000)

[2] 지출 기안       DRAFT   lines: [{ 여비교통비, 130,000 }]
    ↓ submit
[3] 결재 대기       PENDING                    (예산 존재 검증)
    ↓ approve
[4] 승인 완료       APPROVED                   budgets.committed += 130,000
    ↓ post                                    (available 즉시 감소)
[5] 전기 완료       EXECUTED                   budgets.committed → executed 이동
                   posted_voucher_id 연결     Voucher 자동 생성 (차=대)
```

상태 전이는 엔티티가 스스로 검증:

```java
// Expenditure.java
public void approve() {
    if (status != ExpenditureStatus.PENDING) {
        throw new IllegalStateException(
            "PENDING 상태에서만 승인 가능합니다. 현재: " + status);
    }
    this.status = ExpenditureStatus.APPROVED;
}
```

`GlobalExceptionHandler` 가 `IllegalStateException → COM-001` 로 매핑. 잘못된 전이는 DB 도달 전에 차단된다.

### 4.2 `committed` 선점이 왜 중요한가

```
     100만원 예산, 95만원 집행된 상태

     User A : 10만원 기안 → 승인 요청
     User B :  5만원 기안 → 승인 요청 (동시)
```

둘 다 **잔액 5만원 > 청구액** 이라 승인 시 통과될 수 있다. 전기 시점에야 한쪽이 실패하는데, 이미 승인 도장이 찍혔으니 복구 비용이 크다.

**해결**: 승인 시점에 `committed` 에 선점시키고, 전기 시점에 `executed` 로 옮긴다. 동시성은 DB 락 + `CHECK (executed + committed <= adjusted)` 로 원자적 방어.

```java
// Budget.java
public void commit(long amountMinor) {
    if (status != BudgetStatus.CONFIRMED) {
        throw new IllegalStateException("CONFIRMED 예산만 선점 가능: " + status);
    }
    if (availableAmountMinor() < amountMinor) {
        throw new IllegalArgumentException(
            "예산 잔액(%d)이 요청 금액(%d)보다 적습니다"
                .formatted(availableAmountMinor(), amountMinor));
    }
    this.committedAmountMinor += amountMinor;
}
```

### 4.3 4가지 상태 전이 메서드

모든 불변조건을 `Budget` 엔티티가 소유한다:

| 메서드 | 시점 | 효과 |
|---|---|---|
| `commit(n)` | 결의서 승인 | `committed += n` |
| `releaseCommit(n)` | 결의서 취소 (APPROVED→CANCELED) | `committed -= n` |
| `execute(n)` | 전표 전기 | `committed -= n`, `executed += n` |
| `reverseExecute(n)` | 역분개 | `executed -= n` |

서비스 레이어는 얇게 유지. 불변조건 검증은 엔티티 안에만.

<div class="page-break"></div>

## 5. M5. 복식부기 전표와 3중 방어

### 5.1 모든 거래는 전표로 수렴

지출결의서·감가상각·처분·수기 — 어디서 발생하든 최종 기록은 `vouchers`/`voucher_lines`. `source_type` + `source_id` 다형 링크로 역추적 가능.

```
VoucherSourceType ∈ {
  EXPENDITURE,      // 결의서 전기
  DEPRECIATION,     // 월 감가상각 배치
  DISPOSAL,         // 자산 처분
  MANUAL,           // 회계 담당 수기
  CLOSING,          // 연결산
  BUDGET_TRANSFER   // (예약)
}
```

### 5.2 3중 방어 — 복식부기 불변조건

**1층. 엔티티 생성자**

```java
// VoucherLine.java
private void validateDebitXorCredit() {
    boolean debit = debitMinor > 0;
    boolean credit = creditMinor > 0;
    if (debit == credit) {
        throw new IllegalArgumentException(
            "전표 라인은 차변·대변 중 정확히 한쪽만 금액을 가져야 합니다"
                + " (debit=%d, credit=%d)".formatted(debitMinor, creditMinor));
    }
}
```

**2층. Aggregate 검증**

```java
// Voucher.java
public void validateBalanced() {
    if (!totalDebitMinor.equals(totalCreditMinor)) {
        throw new IllegalStateException(
            "전표 차·대변 합계가 일치하지 않습니다. debit=%d, credit=%d, diff=%d"
                .formatted(totalDebitMinor, totalCreditMinor,
                           totalDebitMinor - totalCreditMinor));
    }
}

public void post(User postedBy) {
    // ...
    validateBalanced();  // 전기 직전 재검증
    this.status = VoucherStatus.POSTED;
}
```

**3층. DB CHECK 제약** (V1 마이그레이션)

```sql
-- 라인: XOR
CONSTRAINT ck_vline_debit_xor_credit CHECK (
    (debit_minor > 0 AND credit_minor = 0) OR
    (debit_minor = 0 AND credit_minor > 0)
)

-- 전표: 합계 일치
CONSTRAINT ck_vch_balanced CHECK (
    total_debit_minor = total_credit_minor
)
```

3층 중 하나가 실패해도 나머지가 잡는다. 애플리케이션 버그 → 엔티티 생성자가 실패. 엔티티 버그 → Aggregate 검증이 실패. 둘 다 뚫려도 → DB가 거부.

### 5.3 역분개 — 감사추적을 지키는 방식

`DELETE` 는 금지. 잘못된 전표를 "취소" 하려면:

```
원본 전표 V1 (POSTED)
    차변 여비교통비  130,000
    대변 보통예금    130,000

역분개 호출
    ↓

역분개 전표 V2 (POSTED, reverses_voucher_id = V1.id)
    차변 보통예금    130,000    ← 반전
    대변 여비교통비  130,000

원본 V1 → status=REVERSED, reversed_by_voucher_id=V2.id
```

양방향 링크로 "언제 누가 왜 취소했는지" 가 감사에 전부 남는다.

<div class="page-break"></div>

## 6. M6. Spring Batch — Chunk 기반 월 감가상각

### 6.1 왜 Spring Batch 인가

공고에 명시된 우대사항. 하지만 단순히 쓴 게 아니라 **패턴 선택 근거**를 보여주는 것이 중요하다.

**Chunk 기반이 맞는 이유**: 자산 수 N개 각각이 독립적이고 동일 구조의 처리. 실패 시 chunk 단위 롤백이 자연스럽다.

### 6.2 Job 구성

```
monthlyDepreciationJob
  └── depreciationStep (chunk size = 50)
        Reader    → ACTIVE + 상각 미완료 자산 스트리밍
        Processor → 당월 상각액 계산 (정액/정률)
        Writer    → DepreciationEntry + Voucher 생성 + Asset 갱신
```

### 6.3 멱등성 — 재실행해도 안전

```java
@Query("""
    SELECT a FROM Asset a
     WHERE a.status = ACTIVE
       AND a.acquisitionDate <= :periodEndDate
       AND NOT EXISTS (
           SELECT 1 FROM DepreciationEntry d
            WHERE d.asset = a AND d.period.id = :periodId)
    """)
List<Asset> findDepreciableForPeriod(Long periodId, LocalDate periodEndDate);
```

`NOT EXISTS` 필터 + DB의 `UNIQUE(asset_id, period_id)` 제약 = 2중 방어. 테스트 2번 실행해도 새 `DepreciationEntry` 가 생기지 않음 (`runJob_idempotentForSamePeriod` 로 검증).

### 6.4 감가상각 계산 — 1원 오차 방지

**정액법**

```java
private long straightLine(Asset asset, long remaining) {
    long depreciableBase = asset.getAcquisitionCostMinor() - asset.getResidualValueMinor();
    long monthlyBase = depreciableBase / asset.getUsefulLifeMonths();
    return Math.min(monthlyBase, remaining);   // 마지막 달은 잔여 전부 소진
}
```

정수 나눗셈이므로 `acquisitionCost - residual` 이 `usefulLifeMonths` 로 나눠떨어지지 않을 때 자투리가 생긴다. 마지막 달에 **`min(monthlyBase, remaining)`** 으로 잔여를 전부 소진시켜 `bookValue` 가 정확히 `residualValue` 에 도달하도록 처리.

**정률법**

```java
private long decliningBalance(Asset asset, long remaining) {
    BigDecimal cost = BigDecimal.valueOf(asset.getAcquisitionCostMinor());
    BigDecimal residual = BigDecimal.valueOf(Math.max(asset.getResidualValueMinor(), 1L));
    BigDecimal ratio = residual.divide(cost, MC);
    double exponent = 1.0 / asset.getUsefulLifeMonths();
    double rootDbl = Math.pow(ratio.doubleValue(), exponent);
    BigDecimal monthlyRate = BigDecimal.ONE.subtract(BigDecimal.valueOf(rootDbl), MC);
    BigDecimal monthly = BigDecimal.valueOf(asset.getBookValueMinor())
            .multiply(monthlyRate, MC)
            .setScale(0, RoundingMode.HALF_UP);
    return Math.min(monthly.longValueExact(), remaining);
}
```

`BigDecimal` 로 계산 후 원 단위 반올림. `double` 은 `Math.pow` 한 번만 사용.

### 6.5 Writer — `@StepScope` + jobParameters

```java
@Component @StepScope
public class DepreciationWriter implements ItemWriter<DepreciationResult> {

    @Value("#{jobParameters['fiscalYear']}")
    private Long fiscalYear;

    @Value("#{jobParameters['periodMonth']}")
    private Long periodMonth;

    public void write(Chunk<? extends DepreciationResult> chunk) {
        FiscalPeriod period = ...;
        for (DepreciationResult r : chunk) {
            Asset asset = assetRepository.findById(r.assetId()).orElseThrow();
            asset.applyDepreciation(r.amountMinor());
            // Voucher 생성 (차: 감가상각비 / 대: 감가상각누계액)
            // DepreciationEntry 저장
        }
    }
}
```

한 chunk = 한 트랜잭션 → 일부 실패 시 chunk 전체 롤백. 대량 자산도 중간 실패에 내성.

<div class="page-break"></div>

## 7. M7·M11. Spring Batch — Tasklet 기반 월마감 · 연결산

### 7.1 두 패턴을 모두 쓰는 이유

단순히 "둘 다 해봤다" 가 아니라 **언제 어떤 패턴이 맞는지** 를 구분해서 선택한 것.

| 상황 | 패턴 | 근거 |
|---|---|---|
| 자산 N개 각각 동일 처리 | chunk | 아이템 단위 트랜잭션 + chunk 재시작 |
| "월마감"이라는 단발 업무 프로세스 | tasklet | 집계 → 스냅샷 → 상태 전이는 하나의 원자 작업 |
| "연결산"이라는 단발 업무 프로세스 | tasklet | 위와 동일 |

### 7.2 월마감 (M7)

```
POST /api/batch/closing?fiscalYear=2026&periodMonth=4

  → ClosingTasklet
     1) 해당 기간의 POSTED 전표 라인을 (account, department) 별로 집계
        (JPQL + record projection 으로 한 쿼리)
     2) 직전 기간 snapshot 의 closing 을 opening 으로
     3) TrialBalanceSnapshot 저장 (closing = opening + debit − credit)
     4) 시산표 균형 검증 — SUM(debit) = SUM(credit) 아니면 VCH-002
     5) fiscal_periods.status: OPEN → CLOSED
```

검증 먼저, 변경은 나중에. 한 단계라도 실패하면 `@Transactional` 롤백.

### 7.3 연결산 (M11)

```
POST /api/batch/year-closing?fiscalYear=2026

  → YearClosingTasklet
     1) 12개월 존재 체크 + 모두 CLOSED 체크 (OPEN 남아 있으면 거부)
     2) 수익·비용 계정의 연간 잔액 집계
        REVENUE: 잔액 = credit − debit
        EXPENSE: 잔액 = debit − credit
     3) netIncome = totalRevenue − totalExpense
     4) 결산 전표 생성 (12월 말일자, source_type=CLOSING)
        차변: 수익 계정들 (잔액 상쇄)
        대변: 비용 계정들 (잔액 상쇄)
        대변(이익) / 차변(손실): 이익잉여금 (차액 대체)
     5) 12개 월 기간 모두 LOCKED 로 전이
```

### 7.4 `Voucher.postAsClosing()` — 구조적 안전장치

```java
// Voucher.java

public void post(User postedBy) {
    // 일반 전표 — OPEN 기간에만 허용
    if (!period.isOpen()) {
        throw new IllegalStateException(
            "OPEN 상태 기간에만 전기 가능합니다. 현재: " + period.getStatus());
    }
    // ...
}

public void postAsClosing(User postedBy) {
    // 연결산 전용 — sourceType 제한 + LOCKED 는 여전히 거부
    if (sourceType != VoucherSourceType.CLOSING) {
        throw new IllegalStateException(
            "postAsClosing 은 sourceType=CLOSING 에만 사용 가능: " + sourceType);
    }
    if (period.isLocked()) {
        throw new IllegalStateException("LOCKED 기간에는 결산 전표 전기도 불가합니다.");
    }
    // ...
}
```

연결산 전표는 12월(CLOSED 상태)에 찍혀야 함. 그렇다고 일반 `post()` 의 OPEN 체크를 우회할 순 없음. 별도 메서드로 분리하고 `sourceType=CLOSING` 제한을 걸어 오남용을 구조적으로 차단.

### 7.5 `ExecutionContext` 직렬화 함정

첫 구현에서 커스텀 `ClosingResult` record 를 `ExecutionContext` 에 put 했다가 Spring Batch 의 DB 직렬화에서 `NotSerializableException` 발생. 해결:

```java
// 원시 타입으로만 저장
execCtx.putLong("closing.totalDebit", result.totalDebit());
execCtx.putLong("closing.totalCredit", result.totalCredit());
execCtx.putInt("closing.snapshotCount", result.snapshotCount());
execCtx.put("closing.balanced", result.isBalanced());
```

컨트롤러에서 primitive 들을 다시 조립해 응답. 프레임워크의 제약을 코드 구조로 회피한 예.

<div class="page-break"></div>

## 8. M8 + 메서드 레벨 권한 — JWT · `@PreAuthorize`

### 8.1 JWT 파이프라인

```
POST /api/auth/register
  → BCrypt 해시 → User 저장 (기본 role=USER)

POST /api/auth/login
  → 자격 검증 → JWT(HS256, 1h) 발급
  → { accessToken, expiresInSeconds, user }

보호 API
  Authorization: Bearer <token>
  → JwtAuthenticationFilter 가 파싱 → SecurityContext 에 ArcaUserPrincipal 세팅
  → Controller 도달
```

### 8.2 DB 조회 제로 — claim 에 모든 정보

```java
// JwtAuthenticationFilter 가 매 요청마다 SecurityContext 세팅
ArcaUserPrincipal principal = new ArcaUserPrincipal(
    userId, email, /* password */ "", role, /* active */ true);
```

`uid`, `role` 이 이미 claim 에 있어서 매 요청 DB 조회가 없다. 대규모 운영에서 중요한 차이.

### 8.3 Audit 과 Security 통합

```java
@Bean
public AuditorAware<Long> auditorProvider() {
    return () -> {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return Optional.of(SYSTEM_USER_ID);  // Flyway·Batch·필터오프 테스트
        }
        if (auth.getPrincipal() instanceof ArcaUserPrincipal principal) {
            return Optional.of(principal.userId());
        }
        return Optional.of(SYSTEM_USER_ID);
    };
}
```

- 인증 사용자 → 그 id 가 `created_by` / `updated_by`
- 인증 없음(Flyway 시드, Spring Batch, 필터 없는 테스트) → SYSTEM(0L)

감사 정합성이 보안 레이어와 자연스럽게 연결됨.

### 8.4 메서드 레벨 권한 (`@PreAuthorize`)

배치 엔드포인트 3개는 ADMIN 만 허용:

```java
@PostMapping
@PreAuthorize("hasRole('ADMIN')")
public ApiResponse<...> run(...) { ... }
```

### 8.5 공통 응답 규약 유지

Spring Security 의 `AuthenticationEntryPoint` / `AccessDeniedHandler` 는 서블릿 필터 단이라 `@ExceptionHandler` 가 안 잡는다. 두 군데서 처리해야 공통 규약이 유지됨:

```java
// SecurityConfig — 필터 단 거부
.exceptionHandling(eh -> eh
    .authenticationEntryPoint((req, res, ex) ->
        writeError(res, "COM-002", "인증이 필요합니다."))
    .accessDeniedHandler((req, res, ex) ->
        writeError(res, "COM-003", "권한이 없습니다.")))

// GlobalExceptionHandler — 메서드 레벨 AOP 단 거부
@ExceptionHandler({AccessDeniedException.class, AuthorizationDeniedException.class})
public ResponseEntity<ApiResponse<Void>> handleAccessDenied(RuntimeException e) {
    return ResponseEntity.ok(ApiResponse.fail(
        ErrorCode.FORBIDDEN.getCode(), ErrorCode.FORBIDDEN.getMessage()));
}
```

둘 다 HTTP 200 + `{success:false, error:{code,message}}`.

<div class="page-break"></div>

## 9. M9–M10. 프론트엔드와 CI

### 9.1 Vue 3 + TypeScript 구성

**화면 6개**

| 경로 | 역할 |
|---|---|
| `/login` | JWT 발급 + localStorage 저장. V2 시드 계정 미리 채움 |
| `/dashboard` | KPI 4종(편성/집행/선점/잔여) + 시산표 요약 |
| `/budgets` | 부서×계정 예산 그리드, 집행률 표시 |
| `/expenditures` | 내 기안 문서 + 상태 필터 |
| `/expenditures/new` | **새 지출결의서 기안** (동적 라인, 생성+상신 원스텝) |
| `/trial-balances` | 시산표 스냅샷 + 차대변 균형 검증 |

### 9.2 공통 인프라

```typescript
// axios 인터셉터 — 요청엔 JWT, 응답은 공통 규약 unwrap
api.interceptors.request.use((config) => {
  const token = localStorage.getItem(STORAGE_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use((response) => {
  const body = response.data
  if (body.success === false) {
    throw new ApiCallError(body.error.code, body.error.message)
  }
  return response
})
```

Pinia 스토어는 토큰·유저 정보를 localStorage 로 영속화. 라우터 가드는 미인증 요청을 `/login` 으로 리다이렉트.

### 9.3 지출결의서 기안 화면 — 동적 라인

```vue
<tr v-for="(line, idx) in lines" :key="idx">
  <td>
    <select v-model="line.accountId">
      <option v-for="a in accounts" :key="a.id" :value="a.id">
        {{ a.code }} · {{ a.name }}
      </option>
    </select>
  </td>
  <td class="num">
    <input v-model.number="line.amount" type="number" min="1" />
  </td>
  ...
</tr>
```

"생성 후 바로 결재 상신" 체크박스가 핵심 UX — POST `/expenditures` 후 POST `/{id}/submit` 을 연쇄 호출해 DRAFT → PENDING 한 번에 이동.

### 9.4 GitHub Actions CI

```yaml
jobs:
  backend:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4 { java-version: '21', distribution: temurin }
      - uses: gradle/actions/setup-gradle@v4
      - run: ./gradlew build --no-daemon --stacktrace
      - uses: actions/upload-artifact@v4
        if: always()
        with: { name: backend-test-results, path: backend/build/reports/tests/test }

  frontend:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4 { node-version: '22', cache: npm }
      - run: npm ci
      - run: npm run build      # vue-tsc --noEmit && vite build
```

**`concurrency.cancel-in-progress: true`** — 같은 브랜치 연속 push 시 앞 실행 자동 취소 (러너 슬롯 낭비 방지).

<div class="page-break"></div>

## 10. 실전 트러블슈팅 — CI가 잡아낸 버그들

<div class="callout danger">
<div class="callout-title">Incident #1 · Flyway + H2 IDENTITY</div>
<p><strong>로컬 58 tests green · CI AuthControllerTest 3건 실패.</strong> 환경 독립적인 카운터 관리의 중요성을 학습.</p>
</div>

### 10.1 H2 IDENTITY 카운터 드리프트 (V4 마이그레이션 탄생)

**증상**: 로컬에서는 58 tests 모두 통과. CI 에 올리자 `AuthControllerTest` 3건이 PK 충돌로 실패.

```
PRIMARY KEY ON PUBLIC.USERS(ID) ( /* key:1 */ CAST(1 AS BIGINT), 'admin@arca.local', ...)
```

**원인**: H2 의 `GENERATED BY DEFAULT AS IDENTITY` 는 `INSERT ... VALUES (1, ...)` 로 명시 id 를 넣어도 카운터를 그 뒤로 옮기지 않음. V2 시드가 id=1,2,3 을 명시 삽입해도 카운터는 1 에 머무름. 이후 JPA `save()` 가 id=1 을 재발급하려다 충돌.

**로컬에서 왜 재현 안 됐나**: 테스트 실행 순서가 달라 AuthControllerTest 가 다른 테스트 뒤에 돌면서 카운터가 이미 소진돼 있었음. 운 좋게 통과.

**해결 (V4)**:

```sql
ALTER TABLE users             ALTER COLUMN id RESTART WITH 100;
ALTER TABLE departments       ALTER COLUMN id RESTART WITH 100;
ALTER TABLE accounts          ALTER COLUMN id RESTART WITH 100;
ALTER TABLE fiscal_periods    ALTER COLUMN id RESTART WITH 100;
ALTER TABLE asset_categories  ALTER COLUMN id RESTART WITH 100;
```

환경 독립적으로 고쳤고, CI 가 즉시 초록불로 전환됨.

<div class="callout success">
<div class="callout-title">교훈</div>
<p>"로컬에서 괜찮아 보인 것" 의 CI 검증 가치. 이게 CI 의 <strong>교과서적 역할</strong>. 빌드 자동화는 부수 효과일 뿐, 진짜는 <strong>환경 독립적 버그 발견</strong>.</p>
</div>

### 10.2 `ClosingResult` 직렬화 실패

<div class="callout">
<div class="callout-title">Incident #2 · Spring Batch ExecutionContext</div>
<p>커스텀 record 를 ExecutionContext 에 put → DB 직렬화에서 NotSerializableException. 프레임워크 제약을 코드 구조로 회피.</p>
</div>

**증상**: 월마감 Job 실행 후 Step이 `ExitStatus.FAILED`.

```
java.lang.IllegalArgumentException: Value: [ClosingResult[...]] must be serializable.
Object of class: [com.arca.closing.service.ClosingService$ClosingResult]
must be an instance of interface java.io.Serializable
```

**원인**: Spring Batch 가 `ExecutionContext` 를 DB 에 직렬화 저장. 커스텀 record 는 `Serializable` 미구현.

**해결**: 원시 타입으로만 put, 컨트롤러에서 재조립.

```java
execCtx.putLong("closing.totalDebit", result.totalDebit());
execCtx.putInt("closing.snapshotCount", result.snapshotCount());
```

도메인 모델을 프레임워크 요구에 맞춰 굽히지 않고 어댑터 층에서 변환.

### 10.3 `LazyInitializationException` + `@Transactional` 테스트

<div class="callout">
<div class="callout-title">Incident #3 · Hibernate 세션 라이프사이클</div>
<p><code>open-in-view: false</code> 정책을 유지하면서도 DTO 변환 시점만 세션 내로 맞춰 lazy 문제 해결.</p>
</div>

**증상**: 배치 테스트에서 `voucher.getLines().size()` 접근 시 `LazyInitializationException`. `open-in-view: false` 정책이라 세션이 이미 닫힘.

**해결**: DTO 변환을 서비스 레이어 `@Transactional(readOnly=true)` 안에서 수행. 컨트롤러는 DTO 만 반환. Open-in-view 를 끈 채로 lazy 문제 해결.

```java
@Transactional(readOnly = true)
public TrialBalanceSummaryResponse findSummary(int year, int month) {
    // snapshots 조회 + DTO 변환이 모두 세션 내
    return snapshotRepository.findByPeriodIdOrderByAccount_CodeAsc(period.getId())
        .stream().map(TrialBalanceSnapshotResponse::from).toList();
}
```

### 10.4 Rollback 가시성 — 테스트가 너무 구현 상세를 본 사례

<div class="callout">
<div class="callout-title">Incident #4 · Hibernate 1차 캐시</div>
<p>rollback-only 마크 후에도 메모리 상태는 유지되므로 같은 트랜잭션 내 조회는 오염된 값을 본다. 테스트 관점을 '외부 관찰 가능한 불변조건'으로 이동.</p>
</div>

**증상**: `approve_insufficientBudget_fails` 테스트에서 기대했던 Expenditure 상태(`PENDING`)가 아닌 `APPROVED` 로 보임.

**원인**: 서비스 메서드가 `e.approve()` 로 in-memory 상태를 바꾼 뒤 `budget.commit()` 에서 예외. 트랜잭션은 rollback-only 로 마킹되지만 Hibernate 1차 캐시는 여전히 in-memory 엔티티를 들고 있음. 같은 트랜잭션 내 GET 은 캐시된 값을 반환.

**해결**: 테스트의 관점을 바꿈. **실제 커밋되는 쪽(Budget)의 committed=0** 을 검증. Expenditure in-memory 상태는 구현 상세이므로 신경 쓰지 않음.

**교훈**: 테스트는 외부에서 관찰 가능한 불변조건을 확인. 내부 상태 캐싱은 구현 디테일.

<div class="page-break"></div>

## 11. 회고 — 배운 점과 남은 과제

<div class="callout success">
<div class="callout-title">핵심 교훈 3가지</div>
<p>① <strong>도메인 이해가 코드보다 먼저</strong> — ERD 에 박은 제약이 이후 모든 코드를 지킨다.<br/>
② <strong>상태 머신이 도메인의 뼈대</strong> — 엔티티가 전이 검증을 소유하면 서비스는 얇아진다.<br/>
③ <strong>CI 의 진짜 가치는 환경 독립 버그 발견</strong> — 로컬 초록불은 충분한 검증이 아니다.</p>
</div>

### 11.1 도메인 이해가 코드보다 먼저다

M1 ERD 설계에 시간을 쏟은 것이 이후 모든 단계의 속도를 결정했다. 복식부기·감사추적·기간 잠금 같은 제약을 **스키마에 박아두면** 이후 애플리케이션 코드에서 뚫리지 않는다.

만약 ERD 없이 바로 엔티티부터 만들었다면, M5(전표)나 M7(마감) 시점에 `voucher_lines.debit XOR credit` 같은 핵심 불변조건을 처음 떠올렸을 것이고, 그때는 이미 기존 데이터가 위반하고 있을 가능성이 크다. "코드보다 ERD 먼저" 는 이 도메인에서는 룰이 아니라 생존 조건.

### 11.2 상태 머신은 도메인의 뼈대

```
FiscalPeriod : OPEN → CLOSED → LOCKED
Voucher      : DRAFT → POSTED → REVERSED
Expenditure  : DRAFT → PENDING → APPROVED → EXECUTED / CANCELED
Asset        : ACTIVE → FULLY_DEPRECIATED / DISPOSED / IMPAIRED
Budget       : DRAFT → CONFIRMED → FROZEN
```

상태 전이 메서드를 엔티티가 소유(`Voucher.post()`, `Expenditure.approve()` 등)하게 했고, 잘못된 전이는 `IllegalStateException` → `COM-001` 로 매핑. 이것이 **"복잡한 비즈니스 규칙을 코드로 명확히 표현"** 이라는 공고 문구에 대한 답.

### 11.3 CI 의 진짜 가치는 "로컬의 오인" 을 잡아내는 것

V4 마이그레이션은 CI 아니면 발견 못 했을 버그. 58 테스트가 로컬에서 초록불이라도, CI 의 깨끗한 환경에서 다른 순서로 돌 때 드러나는 환경 의존 버그가 있다. 이걸 발견하는 게 CI 의 핵심 역할이지 "빌드 자동화" 는 부차적.

### 11.4 의도적으로 하지 않은 것들

- **Swagger 어노테이션을 과하게 달지 않음** — springdoc 의 자동 추론으로 충분. `@Operation(summary="...")` 도배는 코드 가독성만 해침.
- **Security 를 모든 컨트롤러에 복잡하게 걸지 않음** — 배치 트리거 3개에만 `@PreAuthorize`. 나머지는 필터 단 기본 `authenticated()`. YAGNI.
- **이벤트 기반 아키텍처를 도입하지 않음** — 모놀리스 안에서 도메인 경계는 패키지로 충분. 이벤트 버스는 실제로 분리 필요가 생겼을 때.

### 11.5 남은 과제

현재 범위에서 제외했지만 실무 확장 시 자연스럽게 붙어야 할 것들:

1. **Oracle 통합 테스트** — Testcontainers 로 실제 Oracle XE 띄워서 CI 돌리기. 현재는 H2 로만 검증.
2. **부가세 / 세무** — 세금계산서 발행·신고 연계.
3. **결재선 자동 배정** — 부서·금액별 결재자 테이블 + 결재선 템플릿.
4. **예산 이월** — 연말 미집행 예산을 다음 해로 넘기는 정책.
5. **외화** — `currency_code` + 환율 테이블 + 환산손익.
6. **지출결의서 첨부파일** — S3 연계 + 증빙 OCR.
7. **감사 로그 테이블** — 현재는 row-level `updated_*` 만. 실무는 이력 테이블 별도.

이런 것들이 "확장 가능한 아키텍처로 개선하는 작업" 의 구체적 후보들.

<div class="page-break"></div>

## 12. 부록 — API 카탈로그 · 커밋 히스토리

### 12.1 전체 API

**인증**

| Method | Path | 설명 |
|---|---|---|
| POST | `/api/auth/register` | 회원가입 |
| POST | `/api/auth/login` | 로그인 (JWT 발급) |

**예산 (M3)**

| Method | Path | 설명 |
|---|---|---|
| POST | `/api/budgets` | 편성 |
| GET  | `/api/budgets/{id}` | 단건 |
| GET  | `/api/budgets?fiscalYear=&periodMonth=` | 월별 |
| GET  | `/api/budgets?fiscalYear=&departmentId=` | 부서별 연간 |

**지출결의 (M4)**

| Method | Path | 설명 |
|---|---|---|
| POST | `/api/expenditures` | 기안 (DRAFT) |
| POST | `/api/expenditures/{id}/submit` | 상신 |
| POST | `/api/expenditures/{id}/approve` | 승인 (+committed 선점) |
| POST | `/api/expenditures/{id}/reject` | 반려 |
| POST | `/api/expenditures/{id}/cancel` | 취소 (+선점 복원) |
| POST | `/api/expenditures/{id}/post` | **전기** (+전표 생성) |
| GET  | `/api/expenditures/{id}` | 단건 |
| GET  | `/api/expenditures?drafterId=&status=` | 기안자별 |

**전표 (M5)**

| Method | Path | 설명 |
|---|---|---|
| POST | `/api/vouchers` | 수기 전표 |
| POST | `/api/vouchers/{id}/reverse` | 역분개 |
| GET  | `/api/vouchers/{id}` | 단건 |
| GET  | `/api/vouchers?periodId=` | 기간별 |

**자산 (M6)**

| Method | Path | 설명 |
|---|---|---|
| POST | `/api/assets` | 등록 |
| GET  | `/api/assets/{id}` | 단건 |
| GET  | `/api/assets?status=ACTIVE` | 목록 |
| POST | `/api/assets/{id}/dispose` | 처분 |

**배치 (M6/M7/M11) — 모두 `@PreAuthorize("hasRole('ADMIN')")`**

| Method | Path | 설명 |
|---|---|---|
| POST | `/api/batch/depreciation?fiscalYear=&periodMonth=` | 월 감가상각 (chunk) |
| POST | `/api/batch/closing?fiscalYear=&periodMonth=` | 월마감 (tasklet) |
| POST | `/api/batch/year-closing?fiscalYear=` | 연결산 (tasklet) |

**조회·부가**

| Method | Path | 설명 |
|---|---|---|
| GET  | `/api/trial-balances?fiscalYear=&periodMonth=` | 시산표 |
| GET  | `/api/lookups/{departments\|accounts\|vendors}` | 드롭다운 |
| GET  | `/api/health` | 헬스 (공개) |
| GET  | `/swagger-ui.html` | API 탐색 (공개) |
| GET  | `/v3/api-docs` | OpenAPI JSON |

### 12.2 커밋 히스토리

| # | 커밋 | 내용 |
|---|---|---|
| 1~3 | 초기 | 레포 생성 · Arca 네이밍 · ERD 설계 |
| 4 | M2 | Spring Boot 스캐폴딩 · Flyway V1 |
| 5 | M3 | 예산 도메인 |
| 6 | M4 | 지출결의 + 예산 committed 연동 |
| 7 | M5 | 전표 복식부기 · 역분개 |
| 8 | M6 | 자산 + Spring Batch 감가상각 (chunk) |
| 9 | M7 | 월마감 배치 + 시산표 (tasklet) |
| 10 | README | M1~M7 상태 반영 |
| 11 | M8 | JWT 인증 |
| 12 | M9 | Vue 3 + TS 프론트엔드 |
| 13 | M10 | GitHub Actions CI |
| 14 | V4 | H2 IDENTITY 카운터 수정 (CI 발견) |
| 15 | M11 | 연결산 배치 |
| 16 | 보안+Swagger+Lookup | `@PreAuthorize` + springdoc + 드롭다운 API |
| 17 | 프론트+ERD 문서 | 기안 화면 + ERD 섹션 12 |

### 12.3 실행 방법

**백엔드** (H2 in-memory, 기본 프로파일)

```bash
cd backend
./gradlew bootRun
# → http://localhost:9090
# → Swagger UI: http://localhost:9090/swagger-ui.html
```

**프론트엔드**

```bash
cd frontend
npm install
npm run dev
# → http://localhost:5174
# 로그인: admin@arca.local / password1!
```

**테스트**

```bash
cd backend
./gradlew test
# → 58 tests, all green
```

---

<div class="footer-tag">

**Arca** · 2026-04 · [github.com/GEONHO96/arca](https://github.com/GEONHO96/arca)

</div>
