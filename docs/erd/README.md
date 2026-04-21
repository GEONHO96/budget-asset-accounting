# Arca — 데이터 모델 (ERD)

회계 도메인은 **한 번 잘못 설계하면 복구 불가**에 가깝다. 전표가 쌓이기 시작한 뒤 스키마를 바꾸면 이미 기록된 분개의 해석이 달라져 시산표가 틀어진다. 그래서 이 문서가 코드보다 먼저 온다.

> 🎯 본 ERD의 원칙은 "**1원 오차도 허용하지 않는다**"는 회계의 대원칙에서 출발한다.

---

## 목차

1. [핵심 설계 원칙](#1-핵심-설계-원칙)
2. [도메인 구성 개요](#2-도메인-구성-개요)
3. [공통 마스터](#3-공통-마스터)
4. [예산 도메인](#4-예산-도메인)
5. [집행 도메인](#5-집행-도메인)
6. [자산 도메인](#6-자산-도메인)
7. [전표·원장 도메인](#7-전표원장-도메인)
8. [전체 ERD](#8-전체-erd)
9. [주요 시나리오별 데이터 흐름](#9-주요-시나리오별-데이터-흐름)
10. [인덱스·제약 요약](#10-인덱스제약-요약)
11. [용어 사전](#11-용어-사전)

---

## 1. 핵심 설계 원칙

### 1.1 금액은 정수(`BIGINT`, 원 단위)로 저장
```
amount_minor   BIGINT NOT NULL
```
- `DECIMAL`/`NUMBER`는 DB·언어·드라이버마다 반올림 규칙이 미묘하게 다르다. 정수는 다르지 않다.
- 원화 전용이므로 `minor unit = 1원`. (외화 확장 시 `currency_code` + scale 필요)
- Java에서는 `long` 또는 `BigInteger`로 매핑. 계산이 필요할 때만 `BigDecimal.valueOf(n)`로 승격.

### 1.2 복식부기(Double-Entry)는 스키마로 강제한다
```
voucher_lines (voucher_id, debit_minor, credit_minor)
```
- 각 라인은 **차변 OR 대변** 중 한쪽만 > 0 (CHECK 제약).
- 전표(`vouchers`) 단위로 `SUM(debit) = SUM(credit)`을 애플리케이션 + 트리거로 이중 검증.
- 전표 단위 분개 일치는 **회계의 헌법**이다.

### 1.3 하드 삭제 없음 — 역분개(Reversal)로 취소
- `vouchers.status ∈ {DRAFT, POSTED, REVERSED}`
- 잘못된 전표는 **반대 분개**를 생성해 상쇄한다. `DELETE`는 감사추적 파괴이므로 금지.
- 원본 전표에 `reversed_by_voucher_id`, 역분개 전표에 `reverses_voucher_id`로 양방향 링크.

### 1.4 회계기간 잠금(Period Close)
- `fiscal_periods.status ∈ {OPEN, CLOSED, LOCKED}`
- `LOCKED` 기간을 참조하는 전표는 **생성·수정·삭제 모두 불가** (DB 트리거 + 서비스 레이어 이중 체크).
- 월마감 배치가 `OPEN → CLOSED`, 최종 결산이 `CLOSED → LOCKED` 전이.

### 1.5 감사 컬럼은 모든 테이블 공통
```
created_at    TIMESTAMP NOT NULL
created_by    BIGINT    NOT NULL  -- users.id
updated_at    TIMESTAMP NOT NULL
updated_by    BIGINT    NOT NULL
```
JPA `@EntityListeners(AuditingEntityListener.class)` + `@CreatedDate` / `@LastModifiedDate` / `@CreatedBy` / `@LastModifiedBy`로 자동 주입.

### 1.6 Surrogate PK + Business Key 병행
- PK는 `BIGINT IDENTITY` (대리키).
- 업무용 고유키는 별도 `code` 컬럼 + `UNIQUE` 제약. 예: `accounts.code = '511101'` (여비교통비).
- 이유: 코드 체계가 리팩터링되어도 외래키가 무너지지 않는다.

### 1.7 Soft Delete는 `status` 로만
- `is_deleted BOOLEAN` 이중 상태를 두지 않는다. 상태는 `status ENUM` 하나로 수렴.
- 질의 필터링은 뷰(`v_active_budgets` 등)로 캡슐화.

---

## 2. 도메인 구성 개요

```
┌──────────────────┐
│  공통 마스터     │  users, departments, accounts, fiscal_periods, vendors
└────────┬─────────┘
         │
   ┌─────┴──────┬──────────────┬─────────────┐
   │            │              │             │
┌──▼───┐   ┌────▼─────┐   ┌────▼────┐   ┌────▼────┐
│ 예산 │   │  집행    │   │  자산   │   │ 수기전표│
└──┬───┘   └────┬─────┘   └────┬────┘   └────┬────┘
   │            │              │             │
   │  (예산 차감)│  (전표 생성) │(감가/처분) │
   │            │              │             │
   └────────────┴──────▼───────┴─────────────┘
                 ┌─────▼──────┐
                 │전표 · 원장 │  vouchers, voucher_lines
                 │ (종착역)   │
                 └─────┬──────┘
                       │
                 ┌─────▼──────┐
                 │  마감 배치 │  trial_balance_snapshot
                 └────────────┘
```

**핵심 원칙**: 모든 거래는 최종적으로 **전표(voucher)** 로 귀결된다. 지출결의서·감가상각·처분은 각자 자기 테이블에 남되, 회계적 효과는 항상 `vouchers` + `voucher_lines`로 기록되어 원장·시산표·재무제표의 유일한 원천이 된다.

---

## 3. 공통 마스터

### 3.1 `users` — 사용자
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK, IDENTITY | |
| `email` | VARCHAR(100) | UNIQUE, NOT NULL | 로그인 ID |
| `password` | VARCHAR(100) | NOT NULL | BCrypt 해시 |
| `name` | VARCHAR(50) | NOT NULL | |
| `department_id` | BIGINT | FK → departments | |
| `role` | VARCHAR(20) | NOT NULL | `USER`, `APPROVER`, `ACCOUNTANT`, `ADMIN` |
| `status` | VARCHAR(20) | NOT NULL | `ACTIVE`, `INACTIVE` |
| + 감사 컬럼 4종 | | | |

### 3.2 `departments` — 부서 (자기참조 트리)
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `code` | VARCHAR(20) | UNIQUE, NOT NULL | 예: `ACC-01` |
| `name` | VARCHAR(100) | NOT NULL | |
| `parent_id` | BIGINT | FK → departments | 루트는 NULL |
| `cost_center` | VARCHAR(20) | | 원가부서 코드 (예산 집계 기준) |
| `status` | VARCHAR(20) | NOT NULL | `ACTIVE`, `INACTIVE` |

### 3.3 `accounts` — 계정과목 (자기참조 트리, 한국식 코드 체계)
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `code` | VARCHAR(20) | UNIQUE, NOT NULL | `511101` |
| `name` | VARCHAR(100) | NOT NULL | `여비교통비` |
| `account_type` | VARCHAR(20) | NOT NULL | `ASSET`, `LIABILITY`, `EQUITY`, `REVENUE`, `EXPENSE` |
| `normal_balance` | VARCHAR(10) | NOT NULL | `DEBIT` or `CREDIT` (차변 또는 대변이 정상) |
| `parent_id` | BIGINT | FK → accounts | |
| `level` | INT | NOT NULL | 1: 대분류, 2: 중분류, ... |
| `is_leaf` | BOOLEAN | NOT NULL | 리프만 전표 입력 허용 |
| `status` | VARCHAR(20) | NOT NULL | |

> **`normal_balance` 존재 이유**: 자산·비용은 차변 정상, 부채·자본·수익은 대변 정상. 분개 방향성 자동 검증에 사용.

### 3.4 `fiscal_periods` — 회계기간
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `fiscal_year` | INT | NOT NULL | 2026 |
| `period_month` | INT | NOT NULL | 1~12 |
| `start_date` | DATE | NOT NULL | |
| `end_date` | DATE | NOT NULL | |
| `status` | VARCHAR(20) | NOT NULL | `OPEN`, `CLOSED`, `LOCKED` |
| `closed_at` | TIMESTAMP | | 월마감 배치 완료 시각 |
| `locked_at` | TIMESTAMP | | 연결산 후 락 시각 |
| UNIQUE | | | (`fiscal_year`, `period_month`) |

### 3.5 `vendors` — 거래처
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `biz_no` | VARCHAR(20) | UNIQUE | 사업자등록번호 (하이픈 제거) |
| `name` | VARCHAR(200) | NOT NULL | |
| `representative` | VARCHAR(50) | | 대표자명 |
| `contact` | VARCHAR(50) | | |
| `status` | VARCHAR(20) | NOT NULL | |

---

## 4. 예산 도메인

### 4.1 `budgets` — 예산 편성 (부서 × 계정과목 × 월)
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `fiscal_year` | INT | NOT NULL | 2026 |
| `period_month` | INT | NOT NULL | 1~12 (연간 예산은 0 또는 별도 플래그로 분리 가능) |
| `department_id` | BIGINT | FK, NOT NULL | |
| `account_id` | BIGINT | FK, NOT NULL | 리프 계정만 |
| `initial_amount_minor` | BIGINT | NOT NULL | 편성 최초 금액 |
| `adjusted_amount_minor` | BIGINT | NOT NULL | 조정 누계 반영 후 |
| `executed_amount_minor` | BIGINT | NOT NULL DEFAULT 0 | 집행 완료 누계 |
| `committed_amount_minor` | BIGINT | NOT NULL DEFAULT 0 | 승인 대기 중 선점액 (희귀하지만 중요) |
| `status` | VARCHAR(20) | NOT NULL | `DRAFT`, `CONFIRMED`, `FROZEN` |
| UNIQUE | | | (`fiscal_year`, `period_month`, `department_id`, `account_id`) |

> **`committed` vs `executed`**: 지출결의서가 **승인(APPROVED)** 되면 `committed`에 잡히고, 전표 전기(POST) 시점에 `committed` → `executed`로 이동. 승인만 된 상태로 예산이 실제 차감되지 않으면 동시 기안 시 예산 초과가 발생한다.

### 4.2 `budget_adjustments` — 예산 조정 이력
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `adjustment_type` | VARCHAR(20) | NOT NULL | `INCREASE`, `DECREASE`, `TRANSFER` |
| `from_budget_id` | BIGINT | FK → budgets | `TRANSFER`/`DECREASE`에서 사용 |
| `to_budget_id` | BIGINT | FK → budgets | `TRANSFER`/`INCREASE`에서 사용 |
| `amount_minor` | BIGINT | NOT NULL | |
| `reason` | VARCHAR(500) | NOT NULL | |
| `requested_by` | BIGINT | FK → users | |
| `approved_by` | BIGINT | FK → users | |
| `approved_at` | TIMESTAMP | | |
| `status` | VARCHAR(20) | NOT NULL | `PENDING`, `APPROVED`, `REJECTED` |

---

## 5. 집행 도메인

### 5.1 `expenditures` — 지출결의서
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `doc_no` | VARCHAR(30) | UNIQUE, NOT NULL | `EXP-2026-000123` |
| `title` | VARCHAR(200) | NOT NULL | |
| `department_id` | BIGINT | FK, NOT NULL | |
| `drafter_id` | BIGINT | FK → users, NOT NULL | 기안자 |
| `vendor_id` | BIGINT | FK → vendors | |
| `total_amount_minor` | BIGINT | NOT NULL | 라인 합계 (정합성 검증용 캐시) |
| `payment_due_date` | DATE | | |
| `status` | VARCHAR(20) | NOT NULL | `DRAFT`, `PENDING`, `APPROVED`, `REJECTED`, `EXECUTED`, `CANCELED` |
| `submitted_at` | TIMESTAMP | | |
| `posted_voucher_id` | BIGINT | FK → vouchers | 전기 완료 시 연결 |

### 5.2 `expenditure_lines` — 지출결의서 라인 (계정별 분개 힌트)
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `expenditure_id` | BIGINT | FK, NOT NULL | |
| `line_no` | INT | NOT NULL | |
| `account_id` | BIGINT | FK, NOT NULL | 집행 계정 (비용 계정 중심) |
| `department_id` | BIGINT | FK | 원가부서 (결의서의 대표 부서와 다를 수 있음) |
| `amount_minor` | BIGINT | NOT NULL | |
| `description` | VARCHAR(500) | | |
| UNIQUE | | | (`expenditure_id`, `line_no`) |

### 5.3 `expenditure_approvals` — 결재선·이력
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `expenditure_id` | BIGINT | FK, NOT NULL | |
| `approver_id` | BIGINT | FK → users, NOT NULL | |
| `order_no` | INT | NOT NULL | 결재선 순서 |
| `action` | VARCHAR(20) | | `APPROVE`, `REJECT`, `PENDING` |
| `comment` | VARCHAR(500) | | |
| `acted_at` | TIMESTAMP | | |

---

## 6. 자산 도메인

### 6.1 `asset_categories` — 자산분류
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `code` | VARCHAR(20) | UNIQUE | `TANG-01` |
| `name` | VARCHAR(100) | NOT NULL | 노트북, 건물, 소프트웨어 라이선스 |
| `asset_type` | VARCHAR(20) | NOT NULL | `TANGIBLE`, `INTANGIBLE` |
| `default_useful_life_months` | INT | NOT NULL | 기본 내용연수 (월) |
| `default_depreciation_method` | VARCHAR(20) | NOT NULL | `STRAIGHT_LINE`, `DECLINING_BALANCE` |
| `asset_account_id` | BIGINT | FK → accounts | 자산 계정 (예: 비품) |
| `depreciation_expense_account_id` | BIGINT | FK → accounts | 감가상각비 |
| `accumulated_depreciation_account_id` | BIGINT | FK → accounts | 감가상각누계액 |

> **FK 3종 세트가 핵심**: 자산 취득·감가·처분 시 분개에 쓸 계정을 분류가 소유. 비즈니스 룰이 메타데이터로 들어간다.

### 6.2 `assets` — 자산
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `asset_no` | VARCHAR(30) | UNIQUE, NOT NULL | `AST-2026-000042` |
| `name` | VARCHAR(200) | NOT NULL | |
| `category_id` | BIGINT | FK, NOT NULL | |
| `department_id` | BIGINT | FK, NOT NULL | 사용 부서 |
| `acquisition_date` | DATE | NOT NULL | 취득일 |
| `acquisition_cost_minor` | BIGINT | NOT NULL | 취득원가 |
| `residual_value_minor` | BIGINT | NOT NULL DEFAULT 0 | 잔존가치 |
| `useful_life_months` | INT | NOT NULL | 내용연수 (분류 기본값 오버라이드 가능) |
| `depreciation_method` | VARCHAR(20) | NOT NULL | |
| `accumulated_depreciation_minor` | BIGINT | NOT NULL DEFAULT 0 | 캐시 (성능용) |
| `book_value_minor` | BIGINT | NOT NULL | 장부가 = 취득원가 − 상각누계 |
| `status` | VARCHAR(20) | NOT NULL | `ACTIVE`, `FULLY_DEPRECIATED`, `DISPOSED`, `IMPAIRED` |
| `source_expenditure_id` | BIGINT | FK → expenditures | 취득을 만든 지출결의서 (있을 경우) |
| CHECK | | | `book_value_minor >= residual_value_minor` |

### 6.3 `depreciation_entries` — 월별 감가상각 내역
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `asset_id` | BIGINT | FK, NOT NULL | |
| `period_id` | BIGINT | FK → fiscal_periods, NOT NULL | |
| `depreciation_amount_minor` | BIGINT | NOT NULL | 당월 상각액 |
| `accumulated_after_minor` | BIGINT | NOT NULL | 상각 후 누계 |
| `book_value_after_minor` | BIGINT | NOT NULL | 상각 후 장부가 |
| `posted_voucher_id` | BIGINT | FK → vouchers | |
| UNIQUE | | | (`asset_id`, `period_id`) — 월 1회 상각 강제 |

### 6.4 `asset_disposals` — 처분
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `asset_id` | BIGINT | FK, NOT NULL | |
| `disposal_date` | DATE | NOT NULL | |
| `disposal_type` | VARCHAR(20) | NOT NULL | `SALE`, `SCRAP`, `DONATION` |
| `disposal_amount_minor` | BIGINT | NOT NULL DEFAULT 0 | 처분가액 (매각대금 등) |
| `gain_loss_minor` | BIGINT | NOT NULL | 처분손익 = 처분가 − 장부가 (양수=이익, 음수=손실) |
| `reason` | VARCHAR(500) | | |
| `posted_voucher_id` | BIGINT | FK → vouchers | |

---

## 7. 전표·원장 도메인

### 7.1 `vouchers` — 전표 헤더
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `voucher_no` | VARCHAR(30) | UNIQUE, NOT NULL | `VCH-202604-000135` |
| `period_id` | BIGINT | FK, NOT NULL | |
| `voucher_date` | DATE | NOT NULL | 전표일자 (기간 내에 속해야 함) |
| `source_type` | VARCHAR(30) | NOT NULL | `EXPENDITURE`, `DEPRECIATION`, `DISPOSAL`, `BUDGET_TRANSFER`, `MANUAL`, `CLOSING` |
| `source_id` | BIGINT | | 원천 테이블의 id (다형적 링크) |
| `description` | VARCHAR(500) | | |
| `total_debit_minor` | BIGINT | NOT NULL | `SUM(lines.debit)` 캐시 |
| `total_credit_minor` | BIGINT | NOT NULL | `SUM(lines.credit)` 캐시 |
| `status` | VARCHAR(20) | NOT NULL | `DRAFT`, `POSTED`, `REVERSED` |
| `posted_at` | TIMESTAMP | | |
| `posted_by` | BIGINT | FK → users | |
| `reverses_voucher_id` | BIGINT | FK → vouchers | 이 전표가 역분개라면 원본 PK |
| `reversed_by_voucher_id` | BIGINT | FK → vouchers | 이 전표가 역분개 당했다면 역분개 PK |
| CHECK | | | `total_debit_minor = total_credit_minor` (복식부기 헌법) |

### 7.2 `voucher_lines` — 전표 라인 (분개)
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `voucher_id` | BIGINT | FK, NOT NULL | |
| `line_no` | INT | NOT NULL | |
| `account_id` | BIGINT | FK, NOT NULL | 리프 계정만 |
| `department_id` | BIGINT | FK | 원가부서 (원장 조회 기준) |
| `debit_minor` | BIGINT | NOT NULL DEFAULT 0 | |
| `credit_minor` | BIGINT | NOT NULL DEFAULT 0 | |
| `description` | VARCHAR(500) | | |
| UNIQUE | | | (`voucher_id`, `line_no`) |
| CHECK | | | `(debit_minor > 0 AND credit_minor = 0) OR (debit_minor = 0 AND credit_minor > 0)` |

> **파티셔닝 힌트(Oracle)**: 대용량 시 `voucher_lines`를 `voucher_id` 또는 `period_id`로 RANGE 파티셔닝 고려. 마감된 파티션은 read-only 표시.

### 7.3 `trial_balance_snapshots` — 월별 시산표 스냅샷
| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| `id` | BIGINT | PK | |
| `period_id` | BIGINT | FK, NOT NULL | |
| `account_id` | BIGINT | FK, NOT NULL | |
| `department_id` | BIGINT | FK | NULL 가능 (전사 합계 행) |
| `opening_balance_minor` | BIGINT | NOT NULL | 월초 |
| `debit_sum_minor` | BIGINT | NOT NULL | 월 차변 합 |
| `credit_sum_minor` | BIGINT | NOT NULL | 월 대변 합 |
| `closing_balance_minor` | BIGINT | NOT NULL | 월말 |
| `generated_at` | TIMESTAMP | NOT NULL | 배치 실행 시각 |
| UNIQUE | | | (`period_id`, `account_id`, `department_id`) |

> **스냅샷을 왜 쓰나?**: 원장 합산은 비용이 크고, 과거 기간 리포트는 매번 다시 집계할 이유가 없다. 마감 시 한 번 계산 → 이후 조회는 스냅샷 조회로 O(1) 응답.

---

## 8. 전체 ERD

> 💡 GitHub에서 이 문서를 열면 아래 Mermaid 다이어그램이 자동 렌더링됩니다.

```mermaid
erDiagram
    USERS ||--o{ EXPENDITURES : "drafts"
    USERS ||--o{ EXPENDITURE_APPROVALS : "approves"
    DEPARTMENTS ||--o{ USERS : "belongs to"
    DEPARTMENTS ||--o{ DEPARTMENTS : "parent of"
    DEPARTMENTS ||--o{ BUDGETS : "owns"
    DEPARTMENTS ||--o{ EXPENDITURES : "requests"
    DEPARTMENTS ||--o{ ASSETS : "uses"

    ACCOUNTS ||--o{ ACCOUNTS : "parent of"
    ACCOUNTS ||--o{ BUDGETS : "classifies"
    ACCOUNTS ||--o{ EXPENDITURE_LINES : "classifies"
    ACCOUNTS ||--o{ VOUCHER_LINES : "classifies"

    FISCAL_PERIODS ||--o{ BUDGETS : "scopes"
    FISCAL_PERIODS ||--o{ VOUCHERS : "scopes"
    FISCAL_PERIODS ||--o{ DEPRECIATION_ENTRIES : "scopes"
    FISCAL_PERIODS ||--o{ TRIAL_BALANCE_SNAPSHOTS : "scopes"

    BUDGETS ||--o{ BUDGET_ADJUSTMENTS : "adjusted by (from)"
    BUDGETS ||--o{ BUDGET_ADJUSTMENTS : "adjusted by (to)"

    EXPENDITURES ||--o{ EXPENDITURE_LINES : "has"
    EXPENDITURES ||--o{ EXPENDITURE_APPROVALS : "flows through"
    EXPENDITURES ||--o| VOUCHERS : "posts as"
    VENDORS ||--o{ EXPENDITURES : "paid to"

    ASSET_CATEGORIES ||--o{ ASSETS : "classifies"
    ASSET_CATEGORIES }o--|| ACCOUNTS : "asset acct"
    ASSET_CATEGORIES }o--|| ACCOUNTS : "dep expense acct"
    ASSET_CATEGORIES }o--|| ACCOUNTS : "accum dep acct"
    ASSETS ||--o{ DEPRECIATION_ENTRIES : "depreciated by"
    ASSETS ||--o| ASSET_DISPOSALS : "disposed by"
    ASSETS }o--o| EXPENDITURES : "acquired via"
    DEPRECIATION_ENTRIES }o--|| VOUCHERS : "posted as"
    ASSET_DISPOSALS }o--|| VOUCHERS : "posted as"

    VOUCHERS ||--o{ VOUCHER_LINES : "has"
    VOUCHERS ||--o| VOUCHERS : "reverses"
    VOUCHER_LINES }o--|| DEPARTMENTS : "cost center"
```

> 다이어그램이 복잡해 보이지만 **읽는 법은 단순**하다: 모든 화살표가 `VOUCHERS`로 수렴한다. 회계의 본질이 그렇다.

---

## 9. 주요 시나리오별 데이터 흐름

### 9.1 예산 편성 → 집행 → 전표
```
[1] 예산 편성
    budgets (fiscal_year=2026, month=4, dept=ACC, account=여비교통비, initial=5,000,000, adjusted=5,000,000, executed=0, committed=0, status=CONFIRMED)

[2] 지출결의서 기안 (130,000원 출장비)
    expenditures (doc_no=EXP-2026-000123, status=DRAFT)
    expenditure_lines (1개: account=여비교통비, amount=130,000)

[3] 결재 승인
    expenditures.status = APPROVED
    budgets.committed_amount += 130,000  ← 선점

[4] 전표 전기 (POST)
    vouchers (source_type=EXPENDITURE, source_id=expenditures.id, status=POSTED)
    voucher_lines:
        line 1: 여비교통비 DEBIT  130,000
        line 2: 보통예금   CREDIT 130,000
    budgets.committed_amount -= 130,000
    budgets.executed_amount  += 130,000
    expenditures.status = EXECUTED
    expenditures.posted_voucher_id = vouchers.id
```

### 9.2 자산 취득 → 월 감가상각 → 처분
```
[1] 취득 (지출결의서와 연계)
    expenditures 전기 → vouchers 생성 (비품 DEBIT / 보통예금 CREDIT)
    assets 등록 (acquisition_cost=2,000,000, useful_life=36개월)

[2] 매월 말 감가상각 배치 (Spring Batch)
    각 ACTIVE 자산에 대해:
        depreciation_entries 1행 생성 (약 55,555원)
        vouchers 생성 (감가상각비 DEBIT / 감가상각누계액 CREDIT)
        assets.accumulated_depreciation += 55,555
        assets.book_value -= 55,555
    36개월 경과 시 assets.status = FULLY_DEPRECIATED

[3] 처분 (예: 24개월 후 500,000원 매각)
    asset_disposals 등록 (disposal_amount=500,000, gain_loss=계산)
    vouchers 생성:
        현금                    DEBIT  500,000
        감가상각누계액           DEBIT  1,333,320  (24개월 * 55,555)
        비품                              CREDIT 2,000,000
        유형자산처분손실(또는이익) DEBIT/CREDIT 166,680 (차액)
    assets.status = DISPOSED
```

### 9.3 월마감 배치
```
JobFlow:
  Step 1 — 기간 검증 (해당 period가 OPEN 상태인지)
  Step 2 — 모든 ACTIVE 자산 감가상각 포스팅
  Step 3 — (검증) voucher 합계: SUM(debit)=SUM(credit) 확인
  Step 4 — trial_balance_snapshots 생성 (account × department)
  Step 5 — fiscal_periods.status = CLOSED
  Step 6 — 결과 리포트
```

---

## 10. 인덱스·제약 요약

### 10.1 자주 쓰는 쿼리 패턴 → 인덱스
| 쿼리 | 인덱스 |
|---|---|
| 부서·계정별 특정 월 예산 조회 | `budgets(fiscal_year, period_month, department_id, account_id)` — UNIQUE 제약이 곧 인덱스 |
| 특정 기간 전표 원장 조회 | `voucher_lines(account_id, voucher_id)`, `vouchers(period_id, status)` |
| 기안자 기준 결의서 목록 | `expenditures(drafter_id, status, submitted_at DESC)` |
| 자산 월 감가 존재 여부 | `depreciation_entries(asset_id, period_id)` UNIQUE |

### 10.2 DB 레벨 CHECK 제약
- `voucher_lines`: 차변 XOR 대변
- `vouchers`: `total_debit_minor = total_credit_minor`
- `assets`: `book_value_minor >= residual_value_minor`
- `budgets`: `executed_amount_minor + committed_amount_minor <= adjusted_amount_minor` (초과 집행 방지)

### 10.3 트리거 / 서비스 레이어 이중 방어
| 불변조건 | DB CHECK | 서비스 검증 |
|---|---|---|
| 차변=대변 | ✅ | ✅ |
| LOCKED 기간 전표 금지 | 트리거 | ✅ |
| 예산 초과 집행 | CHECK (원자적) | ✅ (pre-check + 재확인) |
| 감가상각 월 1회 | UNIQUE | ✅ |

---

## 11. 용어 사전

| 한글 | 영문 | 설명 |
|---|---|---|
| 분개 | Journal Entry | 하나의 거래를 차·대변으로 쪼개 기록하는 단위 |
| 전표 | Voucher | 분개의 집합 (여러 라인으로 구성) |
| 원장 | Ledger | 계정별로 모아놓은 거래 내역 |
| 총계정원장 | General Ledger | 모든 계정의 원장 총합 |
| 시산표 | Trial Balance | 특정 시점 계정별 차변·대변 잔액 요약 |
| 차변 | Debit | 계정의 왼쪽. 자산·비용 증가 또는 부채·자본·수익 감소 |
| 대변 | Credit | 계정의 오른쪽. 반대 |
| 복식부기 | Double-Entry | 모든 거래를 차·대변으로 짝지어 기록하는 원칙 |
| 차변 정상 | Debit Normal | 차변 증가가 "정상"인 계정 (자산·비용) |
| 감가상각 | Depreciation | 유형자산의 취득원가를 내용연수에 걸쳐 비용화 |
| 상각 | Amortization | 무형자산의 감가상각 (용어만 다름) |
| 장부가액 | Book Value | 취득원가 − 감가상각누계 |
| 정액법 | Straight-Line | 매년/매월 동일액 상각 |
| 정률법 | Declining Balance | 장부가에 일정률을 곱해 상각 (초반 큰 금액) |
| 결의 | Expenditure Request | 지출 승인을 받기 위한 사내 문서 |
| 전기 | Posting | 전표를 원장에 확정 반영하는 행위 |
| 마감 | Closing | 해당 기간의 거래를 더 이상 받지 않고 확정 |
| 시산표 일치 | Trial Balance Balanced | 전체 차변 합 = 전체 대변 합. 회계의 핵심 검증 |
| 월마감 | Period Close | 월별 전표를 확정하고 기간 상태를 CLOSED 로 전이 |
| 연결산 | Year-end Closing | 수익·비용을 상쇄하고 당기순손익을 이익잉여금으로 대체, 모든 월을 LOCKED |
| 이익잉여금 | Retained Earnings | 누적 순손익. 자본 계정(대변 정상) |
| 당기순손익 | Net Income (Loss) | 당해 연도 총수익 − 총비용 |

---

## 12. 구현 현황 — 마이그레이션 & 실제 코드 반영

ERD 설계는 M1 시점 문서지만 이후 구현하면서 Flyway 마이그레이션으로 시드·보정이
추가됐다. 현재 레포 기준:

| 버전 | 내용 |
|---|---|
| V1 | 17개 테이블 전부 생성 + 제약조건 |
| V2 | 부서·계정·회계기간·사용자 시드 (2026년 12개월) |
| V3 | 자산분류 4종 시드 + 유형자산처분이익 계정 |
| V4 | H2 IDENTITY 카운터를 시드값 뒤로 RESTART (CI 재현 이슈 대응) |
| V5 | 이익잉여금 계정(320000) 시드 — 연결산 분개용 |

### 12.1 `vouchers.source_type` 실제 분포
M5~M11 을 구현하면서 각 값이 실제로 어떤 코드 경로에서 생성되는지:

| source_type | 생성 주체 | 비고 |
|---|---|---|
| `EXPENDITURE` | `VoucherService.postExpenditure` | 결의서 전기 |
| `DEPRECIATION` | `DepreciationWriter` (Spring Batch chunk) | 월 상각 |
| `DISPOSAL` | `AssetService.dispose` | 자산 처분 |
| `MANUAL` | `VoucherService.createManual` | 회계 담당 수기 |
| `CLOSING` | `YearClosingService.closeYear` | 연결산 (이익잉여금 대체) |
| `BUDGET_TRANSFER` | 미구현 (예산 부서간 이동 설계만) | |

### 12.2 상태 머신 최종 모습
- `FiscalPeriod.status`: `OPEN → CLOSED (월마감 배치) → LOCKED (연결산 배치)`
- `Voucher.status`: `DRAFT → POSTED → REVERSED (역분개 당한 경우)`
- `Expenditure.status`: `DRAFT → PENDING → APPROVED → EXECUTED / CANCELED`,
  `PENDING → REJECTED`, `DRAFT → CANCELED`
- `Asset.status`: `ACTIVE → FULLY_DEPRECIATED / DISPOSED / IMPAIRED`
- `Budget.status`: `DRAFT → CONFIRMED → FROZEN`

### 12.3 Voucher.post() 변형
원래 `post()` 하나만 있었지만, 연결산 전표는 월이 이미 CLOSED 인 상태에서 12월 말일자로
찍혀야 하는 특수 케이스라 `postAsClosing()` 을 추가. `sourceType=CLOSING` 에서만
OPEN 체크를 우회하고, LOCKED 는 여전히 거부 — 구조적으로 오남용 차단.

---

## 다음 단계 (M2 — 백엔드 스캐폴딩) — *완료*

- [x] `backend/` 디렉터리에 Spring Boot 프로젝트 초기화 (Gradle)
- [x] 위 ERD 기반 JPA 엔티티 작성 (공통 마스터부터)
- [x] Flyway 마이그레이션 `V1__init_schema.sql`
- [x] H2 개발 프로파일 + Oracle XE Docker 프로덕션 프로파일
- [x] 공통 응답 규약(`ApiResponse<T>`) 및 에러 핸들러

> 이후 모든 마일스톤은 최상위 [../../README.md](../../README.md) 의 로드맵 참조.
