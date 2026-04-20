# Budget · Expenditure · Asset Accounting System

카카오뱅크 회계자금개발팀 채용공고([#251496](https://recruit.kakaobank.com/jobs/251496))의 업무 영역(예산 / 집행 / 유형·무형 자산 관리)을 참고해 설계한 **금융회계 도메인 학습용 사이드 프로젝트**입니다.

> ⚠️ 본 프로젝트는 카카오뱅크와 무관한 개인 포트폴리오이며, 실제 은행 시스템과는 관련이 없습니다.

---

## 🎯 프로젝트 목표

- 재무회계 도메인(예산 편성·집행·자산)을 **확장 가능한 데이터 모델**로 표현
- **1원의 오차도 허용하지 않는** 정확한 금액 계산 (BigDecimal, 분개 차·대변 일치 검증)
- **Spring Batch** 기반 월말 결산 · 감가상각 일괄 처리
- **RESTful API** 설계와 OpenAPI 문서화
- **Vue 3 + TypeScript** 기반 프론트엔드 구현

---

## 🧱 기술 스택

### Backend
- Java 21, Spring Boot 3.x
- Spring Data JPA, QueryDSL
- Spring Batch (월말 결산, 감가상각)
- Spring Security + JWT
- Oracle XE (Docker) / 개발 단계는 H2
- Gradle (Groovy DSL)

### Frontend
- Vue 3 (Composition API) + TypeScript
- Vite, Pinia, Vue Router
- Axios, Element Plus(또는 Naive UI)

### Infra / Tooling
- Docker, Docker Compose
- GitHub Actions (CI)
- Swagger / springdoc-openapi

---

## 🧩 도메인 범위

### 1. 예산 관리 (Budget)
- 연간/분기/월 예산 편성 (부서 × 계정과목)
- 예산 배분·조정·이월
- 예산 대비 집행률 조회

### 2. 집행 관리 (Expenditure)
- 지출결의서 기안 → 승인 워크플로우
- 승인 시 예산 차감 및 **자동 분개 전표** 생성
- 증빙(세금계산서/영수증) 첨부

### 3. 자산 관리 (Asset)
- 유형자산(노트북, 비품, 건물), 무형자산(소프트웨어 라이선스) 등록
- 정액법 / 정률법 **감가상각 자동 계산** (월 단위 배치)
- 자산 처분 · 폐기 처리 및 처분손익 분개

### 4. 전표 · 원장 (공통)
- 복식부기 분개 (차변 = 대변 검증)
- 총계정원장, 월별 시산표

### 5. 결산 배치
- 월마감 배치 (감가상각, 예산 집행 집계, 시산표 스냅샷)
- Spring Batch `Job` → `Step` → `Chunk` 구조
- 실패 시 재시작 가능하도록 설계

---

## 📂 프로젝트 구조 (예정)

```
budget-asset-accounting/
├── backend/                    # Spring Boot 애플리케이션
│   ├── src/main/java/com/finacc/
│   │   ├── budget/             # 예산 도메인
│   │   ├── expenditure/        # 집행 도메인
│   │   ├── asset/              # 자산 도메인
│   │   ├── ledger/             # 전표·원장 공통
│   │   ├── batch/              # Spring Batch Jobs
│   │   └── common/             # 공통 (보안·에러·응답 등)
│   └── build.gradle
├── frontend/                   # Vue 3 + TS
│   ├── src/
│   │   ├── views/
│   │   ├── components/
│   │   ├── stores/             # Pinia
│   │   └── api/
│   └── package.json
├── docs/                       # ERD, 시퀀스 다이어그램, API 명세
├── docker-compose.yml          # Oracle XE 등
└── README.md
```

---

## 📋 공통 응답 규약

```json
// 성공
{ "success": true, "data": { ... } }

// 실패
{ "success": false, "error": { "code": "BUDGET_EXCEEDED", "message": "예산 잔액 초과" } }
```

---

## 🗺️ 로드맵

- [ ] M1. 프로젝트 스캐폴딩 (Backend / Frontend 기본 구조)
- [ ] M2. 인증·사용자·부서 · 계정과목 마스터
- [ ] M3. 예산 편성 & 조회 API
- [ ] M4. 지출결의서 기안·승인·전표 자동 생성
- [ ] M5. 자산 등록 & 감가상각 배치
- [ ] M6. 월마감 결산 배치 + 시산표
- [ ] M7. 프론트엔드 화면 구현
- [ ] M8. 도커 컴포즈 / CI 파이프라인

---

## 📝 라이선스

MIT
