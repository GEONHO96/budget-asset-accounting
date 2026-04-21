# Arca

[![CI](https://github.com/GEONHO96/arca/actions/workflows/ci.yml/badge.svg)](https://github.com/GEONHO96/arca/actions/workflows/ci.yml)

> *라틴어로 '금고·국고'. 자산과 현금 보관의 원조.*

카카오뱅크 회계자금개발팀 채용공고([#251496](https://recruit.kakaobank.com/jobs/251496))의 업무 영역(예산 / 집행 / 유형·무형 자산 관리)을 참고해 설계한 **금융회계 도메인 포트폴리오 프로젝트**입니다.

> ⚠️ 본 프로젝트는 카카오뱅크와 무관한 개인 포트폴리오이며, 실제 은행 시스템과는 관련이 없습니다.

---

## 🔍 한눈에 보기

| | |
|---|---|
| **무엇을 하는가** | 편성된 예산이 지출결의·결재·전기·감가상각·마감을 거쳐 시산표에 반영되는 **금융회계 전 주기**를 구현 |
| **핵심 불변조건** | 모든 전표에서 `SUM(debit) = SUM(credit)` — DB CHECK 제약 + 애플리케이션 2중 방어 |
| **규모** | 백엔드 100+ 소스 파일, **테스트 44개 all-green**, ERD 17 테이블 |
| **Spring Batch** | **두 가지 패턴 공존** — 감가상각 (chunk-based) + 월마감 (tasklet-based) |
| **상태** | 백엔드 M1~M7 완료. 프론트엔드·JWT·CI 예정 |

---

## 🧩 도메인 구성

```
┌──────────────────────────────────────────────────────────────────┐
│                         공통 마스터                               │
│   users · departments · accounts · fiscal_periods · vendors      │
└───────┬──────────┬───────────┬───────────┬────────────┬──────────┘
        │          │           │           │            │
    ┌───▼───┐  ┌───▼────┐  ┌───▼────┐  ┌───▼────┐  ┌────▼─────┐
    │ 예산  │  │  집행  │  │ 자산   │  │ 수기   │  │ 월마감   │
    │  M3   │  │   M4   │  │  M6    │  │ 전표   │  │   M7     │
    └───┬───┘  └───┬────┘  └───┬────┘  │  M5    │  └────┬─────┘
        │          │           │       └───┬────┘       │
        │ commit   │ post      │ 상각 배치 │            │
        └──────────▼───────────▼───────────▼────────────┘
                       ┌──────▼──────┐
                       │ 전표 · 원장 │
                       │     M5      │
                       │             │
                       │  복식부기   │
                       └──────┬──────┘
                              │
                       ┌──────▼──────────┐
                       │ 시산표 스냅샷   │
                       │      M7         │
                       └─────────────────┘
```

**모든 거래는 최종적으로 `vouchers` 테이블로 수렴**합니다. 지출·감가·처분·수기 — 어디서 오든 종착역은 하나. 회계의 본질이 그렇습니다.

---

## ⚙️ 기술 스택

### Backend (구현 완료)
- **Java 21**, **Spring Boot 3.3.5**
- **Spring Data JPA** (엔티티 기반 CRUD + JPQL 집계)
- **Spring Batch** — chunk 기반(감가상각) / tasklet 기반(마감) 2패턴
- **Spring Validation** — Bean Validation + GlobalExceptionHandler
- **Flyway** — V1~V3 마이그레이션 + V2 시드
- **H2** (개발/테스트) / **Oracle XE** (prod 프로파일, Docker)
- **Lombok**, **Gradle 8.14**

### Frontend (예정)
Vue 3 + TypeScript + Vite + Pinia

### Infra
Docker Compose (Oracle XE), GitHub Actions CI (예정)

---

## 📐 핵심 설계 원칙

1. **금액은 `BIGINT`(원 단위 정수)** — DECIMAL은 언어·드라이버마다 반올림이 미묘하게 다름. 정수는 그렇지 않음.
2. **복식부기를 스키마로 강제** — `CHECK (total_debit_minor = total_credit_minor)`. 라인은 `debit XOR credit`.
3. **하드 삭제 금지 — 역분개로만 취소** — `DELETE`는 감사추적 파괴. 원본 `REVERSED` + 반대 분개 생성.
4. **회계기간 잠금** — `OPEN → CLOSED → LOCKED`. CLOSED 이상 기간엔 voucher 생성 불가 (엔티티 레벨에서 거부).
5. **Surrogate PK + Business Key** — 코드 체계가 바뀌어도 FK 안 깨짐.
6. **status ENUM만으로 soft delete** — `is_deleted` 이중 상태 안 만듦.
7. **감사 컬럼 4종 공통** — JPA Auditing으로 `created_*`/`updated_*` 자동 주입.

자세한 내용: [docs/erd/README.md](docs/erd/README.md)

---

## 🗂 프로젝트 구조

```
arca/
├── backend/                       # Spring Boot 애플리케이션
│   └── src/main/java/com/arca/
│       ├── common/                # ApiResponse, ErrorCode, BaseEntity, ...
│       ├── master/                # users, departments, accounts, periods, vendors
│       ├── budget/          (M3)  # 예산 편성 + 선점·집행·해제
│       ├── expenditure/     (M4)  # 지출결의 워크플로우 + 예산 commit 연동
│       ├── voucher/         (M5)  # 복식부기 전표 + 역분개
│       ├── asset/           (M6)  # 자산 + Spring Batch 감가상각 (chunk)
│       └── closing/         (M7)  # 월마감 + 시산표 + Spring Batch (tasklet)
│   └── src/main/resources/
│       ├── application*.yml
│       └── db/migration/          # Flyway V1 스키마 + V2 시드 + V3 자산분류
├── docs/
│   └── erd/README.md              # 17 테이블 ERD + 설계 결정 + 도메인 시나리오
├── docker-compose.yml             # Oracle XE (선택)
└── README.md                      # (본 문서)
```

---

## 🚀 실행 방법

### 전제 조건
- Java 21 (Temurin 권장)
- 로컬 8080 포트 사용 중이면 서버 포트는 **9090**

### 백엔드 실행 (H2 in-memory, 기본 프로파일)

```bash
cd backend
./gradlew bootRun
```

H2 콘솔: http://localhost:9090/h2-console
- JDBC URL: `jdbc:h2:mem:arca`
- User: `sa`
- Password: (비움)

헬스 체크:
```bash
curl http://localhost:9090/api/health
# → {"success":true,"data":{"service":"arca-backend","status":"UP","timestamp":"..."}}
```

### Oracle XE 프로파일

```bash
docker compose up -d oracle-xe       # 최초 기동은 10~15분
cd backend
./gradlew bootRun --args='--spring.profiles.active=prod'
```

### 테스트 실행

```bash
cd backend
./gradlew test
```

현재 상태: **53개 테스트 전부 green** (인증·연결산 포함)

### 프론트엔드 실행

```bash
cd frontend
npm install
npm run dev
```

- 개발 서버: http://localhost:5174 (5173 은 충돌 방지를 위해 회피)
- `/api` 요청은 Vite proxy 가 백엔드 9090 으로 전달하므로 CORS 설정 불필요
- 기본 로그인: V2 시드의 `admin@arca.local` / `password1!`

---

## 🌐 API 카탈로그

공통 응답 규약 — 모든 API는 HTTP 200, body로 성공/실패 표현:
```json
// 성공
{ "success": true, "data": { ... } }

// 실패
{ "success": false, "error": { "code": "BDG-002", "message": "예산 잔액을 초과했습니다." } }
```

### 예산 (M3)
| 메서드 | 경로 | 설명 |
|---|---|---|
| `POST` | `/api/budgets` | 예산 편성 (연·월·부서·계정 단위) |
| `GET`  | `/api/budgets/{id}` | 단건 조회 |
| `GET`  | `/api/budgets?fiscalYear=&periodMonth=` | 해당 월 전부 |
| `GET`  | `/api/budgets?fiscalYear=&departmentId=` | 해당 부서 연간 |

### 지출결의 (M4)
| 메서드 | 경로 | 설명 |
|---|---|---|
| `POST` | `/api/expenditures` | 기안 (DRAFT) |
| `POST` | `/api/expenditures/{id}/submit` | 결재 상신 (→ PENDING, 예산 존재 검증) |
| `POST` | `/api/expenditures/{id}/approve` | 승인 (→ APPROVED, 예산 `committed` 증가) |
| `POST` | `/api/expenditures/{id}/reject` | 반려 (→ REJECTED) |
| `POST` | `/api/expenditures/{id}/cancel` | 취소 (APPROVED에서면 `committed` 복원) |
| `POST` | `/api/expenditures/{id}/post` | **전기** (→ EXECUTED + 전표 자동 생성) |

### 전표 (M5)
| 메서드 | 경로 | 설명 |
|---|---|---|
| `POST` | `/api/vouchers` | 수기 전표 (`MANUAL`) |
| `POST` | `/api/vouchers/{id}/reverse` | 역분개 |
| `GET`  | `/api/vouchers/{id}` | 단건 |
| `GET`  | `/api/vouchers?periodId=` | 기간별 |

### 자산 (M6)
| 메서드 | 경로 | 설명 |
|---|---|---|
| `POST` | `/api/assets` | 자산 등록 |
| `GET`  | `/api/assets/{id}` | 단건 |
| `GET`  | `/api/assets?status=ACTIVE` | 상태별 목록 |
| `POST` | `/api/assets/{id}/dispose` | 처분 (손익 자동 계산 + 전표) |

### Spring Batch (M6/M7)
| 메서드 | 경로 | 설명 |
|---|---|---|
| `POST` | `/api/batch/depreciation?fiscalYear=&periodMonth=` | 월 감가상각 Job 실행 (chunk) |
| `POST` | `/api/batch/closing?fiscalYear=&periodMonth=` | 월마감 Job 실행 (tasklet) |
| `POST` | `/api/batch/year-closing?fiscalYear=` | 연결산 Job 실행 (tasklet) |

### 시산표 (M7)
| 메서드 | 경로 | 설명 |
|---|---|---|
| `GET` | `/api/trial-balances?fiscalYear=&periodMonth=` | 시산표 스냅샷 + 균형 검증 플래그 |

---

## 💰 주요 비즈니스 시나리오

### 예산 → 집행 → 전기 풀 플로우

```
[1] POST /api/budgets
    → budgets (initial=5,000,000, available=5,000,000)

[2] POST /api/expenditures                       → DRAFT
    lines: [{ accountId: 여비교통비, amount: 130,000 }]

[3] POST /api/expenditures/{id}/submit           → PENDING

[4] POST /api/expenditures/{id}/approve          → APPROVED
    budgets.committed += 130,000                 (available 감소)

[5] POST /api/expenditures/{id}/post             → EXECUTED
    budgets.committed → executed 이동
    자동 생성된 전표:
      차변: 여비교통비   130,000
      대변: 보통예금     130,000   ← 차변 = 대변 ✓
```

### 자산 감가상각 배치

```
[1] POST /api/assets  (취득 1,200,000 / 12개월 / 정액)

[2] POST /api/batch/depreciation?fiscalYear=2026&periodMonth=04
    → DepreciationJob (chunk=50)
       Reader:    ACTIVE + NOT EXISTS(entry for period)
       Processor: 월 상각액 100,000 계산
       Writer:    DepreciationEntry + Voucher 생성 + Asset 갱신
       자동 분개:
         차변: 감가상각비        100,000
         대변: 감가상각누계액_비품 100,000
```

### 월마감

```
POST /api/batch/closing?fiscalYear=2026&periodMonth=04
  → ClosingTasklet
     1) VoucherLine 집계 (account × dept별 debit/credit 합)
     2) 직전 기간 snapshot의 closing을 opening으로
     3) TrialBalanceSnapshot 생성 (closing = opening + debit - credit)
     4) 시산표 균형 검증 (SUM(debit) = SUM(credit))
     5) fiscal_periods.status: OPEN → CLOSED

마감 이후 해당 기간으로 전표 생성 시도 → IllegalStateException (COM-001)
```

---

## 🧪 테스트 현황

| 영역 | 테스트 수 | 주요 검증 |
|---|---|---|
| Context load | 1 | Flyway + JPA validate |
| **예산** (M3) | 8 | 편성·조회·중복 방지·리프 계정 검증 |
| **지출결의** (M4) | 12 | 상태 머신 · 예산 commit/release · 권한 |
| **전표** (M5) | 9 | 복식부기 · 역분개 · 기간 락 |
| **자산** (M6) | 6 | 등록·처분(이익/손실) · 불변조건 |
| **감가상각 배치** (M6) | 2 | Spring Batch chunk 실행 · 멱등성 |
| **월마감 배치** (M7) | 3 | Spring Batch tasklet · 시산표 균형 · 재마감 거부 |
| **합계** | **44** | **전부 green** |

---

## 🗺️ 로드맵

- [x] **M1** — ERD 설계 ([docs/erd/README.md](docs/erd/README.md))
- [x] **M2** — Spring Boot 스캐폴딩 · 공통 인프라 · Flyway V1
- [x] **M3** — 예산 도메인 (편성·조회)
- [x] **M4** — 지출결의서 워크플로우 + 예산 `committed` 연동
- [x] **M5** — 전표 복식부기 · 자동 전기 · 역분개
- [x] **M6** — 자산 관리 + Spring Batch 월 감가상각 (chunk)
- [x] **M7** — 월마감 배치 + 시산표 스냅샷 (tasklet)
- [x] **M8** — JWT 인증 + Spring Security
- [x] **M9** — Vue 3 + TypeScript 프론트엔드 (로그인·대시보드·예산·지출결의·시산표)
- [x] **M10** — GitHub Actions CI (backend 빌드·테스트 + frontend 타입체크·빌드)
- [x] **M11** — 연결산 (수익·비용 상쇄 + 이익잉여금 대체 + 모든 월 LOCKED)

---

## 📚 추가 문서

- **[docs/portfolio/PORTFOLIO.pdf](docs/portfolio/PORTFOLIO.pdf)** — 30페이지 기술 케이스 스터디 PDF (제출용)
- [docs/portfolio/PORTFOLIO.md](docs/portfolio/PORTFOLIO.md) — 위 PDF 의 Markdown 원본
- [docs/erd/README.md](docs/erd/README.md) — 17 테이블 ERD, 설계 원칙, 시나리오별 데이터 흐름, 회계 용어 사전

---

## 📝 라이선스

MIT
