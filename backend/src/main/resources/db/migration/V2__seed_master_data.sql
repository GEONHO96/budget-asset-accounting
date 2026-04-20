-- =============================================================================
-- Arca — V2 seed master data
-- 개발·테스트용 최소 마스터. 운영에는 별도 데이터 로더 또는 Admin API 사용.
--
-- 포함
--   1) 부서 5개 (루트 1 + 본부 4)
--   2) 계정과목 (대/중/소분류 트리 — 예산 테스트에 충분한 수준)
--   3) 2026년 1~12월 회계기간 (모두 OPEN)
--   4) 기본 사용자 3명 (admin, 결재자, 일반)
-- =============================================================================

-- =====================================================
-- 1. 부서
-- =====================================================
INSERT INTO departments (id, code, name, parent_id, cost_center, status, created_at, created_by, updated_at, updated_by) VALUES
  (1, 'HQ',       '본사',           NULL, NULL,    'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (2, 'FIN',      '재무회계본부',   1,    'CC-100','ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (3, 'TECH',     '기술본부',       1,    'CC-200','ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (4, 'HR',       '인사본부',       1,    'CC-300','ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (5, 'OPS',      '운영본부',       1,    'CC-400','ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0);

-- =====================================================
-- 2. 계정과목 (한국 회계 코드 체계 축약)
--    1xxxxx 자산 / 2xxxxx 부채 / 3xxxxx 자본 / 4xxxxx 수익 / 5xxxxx 비용
--    leaf 계정만 전표·예산 입력 허용
-- =====================================================

-- 자산
INSERT INTO accounts (id, code, name, account_type, normal_balance, parent_id, level, is_leaf, status, created_at, created_by, updated_at, updated_by) VALUES
  (1,  '100000', '자산',           'ASSET',  'DEBIT',  NULL, 1, FALSE, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (2,  '110000', '유동자산',       'ASSET',  'DEBIT',  1,    2, FALSE, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (3,  '110100', '현금',           'ASSET',  'DEBIT',  2,    3, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (4,  '110200', '보통예금',       'ASSET',  'DEBIT',  2,    3, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (5,  '120000', '비유동자산',     'ASSET',  'DEBIT',  1,    2, FALSE, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (6,  '120100', '비품',           'ASSET',  'DEBIT',  5,    3, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (7,  '120110', '감가상각누계액_비품', 'ASSET','CREDIT', 5, 3, TRUE,'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (8,  '120200', '소프트웨어',     'ASSET',  'DEBIT',  5,    3, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (9,  '120210', '감가상각누계액_소프트웨어','ASSET','CREDIT',5,3,TRUE,'ACTIVE',CURRENT_TIMESTAMP,0,CURRENT_TIMESTAMP,0);

-- 부채
INSERT INTO accounts (id, code, name, account_type, normal_balance, parent_id, level, is_leaf, status, created_at, created_by, updated_at, updated_by) VALUES
  (10, '200000', '부채',           'LIABILITY','CREDIT',NULL, 1, FALSE, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (11, '210000', '유동부채',       'LIABILITY','CREDIT',10,   2, FALSE, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (12, '210100', '미지급금',       'LIABILITY','CREDIT',11,   3, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0);

-- 자본
INSERT INTO accounts (id, code, name, account_type, normal_balance, parent_id, level, is_leaf, status, created_at, created_by, updated_at, updated_by) VALUES
  (13, '300000', '자본',           'EQUITY', 'CREDIT', NULL, 1, FALSE, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (14, '310000', '자본금',         'EQUITY', 'CREDIT', 13,   2, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0);

-- 수익
INSERT INTO accounts (id, code, name, account_type, normal_balance, parent_id, level, is_leaf, status, created_at, created_by, updated_at, updated_by) VALUES
  (15, '400000', '수익',           'REVENUE','CREDIT', NULL, 1, FALSE, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (16, '410000', '영업수익',       'REVENUE','CREDIT', 15,   2, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0);

-- 비용 (예산·집행 주요 대상)
INSERT INTO accounts (id, code, name, account_type, normal_balance, parent_id, level, is_leaf, status, created_at, created_by, updated_at, updated_by) VALUES
  (17, '500000', '비용',           'EXPENSE','DEBIT',  NULL, 1, FALSE, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (18, '510000', '판매관리비',     'EXPENSE','DEBIT',  17,   2, FALSE, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (19, '511101', '여비교통비',     'EXPENSE','DEBIT',  18,   3, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (20, '511102', '접대비',         'EXPENSE','DEBIT',  18,   3, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (21, '511103', '통신비',         'EXPENSE','DEBIT',  18,   3, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (22, '511104', '소모품비',       'EXPENSE','DEBIT',  18,   3, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (23, '511105', '교육훈련비',     'EXPENSE','DEBIT',  18,   3, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (24, '520000', '감가상각비',     'EXPENSE','DEBIT',  17,   2, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (25, '530000', '유형자산처분손실','EXPENSE','DEBIT', 17,   2, TRUE,  'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0);

-- =====================================================
-- 3. 2026년 회계기간 (월 단위, 모두 OPEN)
-- =====================================================
INSERT INTO fiscal_periods (id, fiscal_year, period_month, start_date, end_date, status, created_at, created_by, updated_at, updated_by) VALUES
  (1,  2026, 1,  DATE '2026-01-01', DATE '2026-01-31', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (2,  2026, 2,  DATE '2026-02-01', DATE '2026-02-28', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (3,  2026, 3,  DATE '2026-03-01', DATE '2026-03-31', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (4,  2026, 4,  DATE '2026-04-01', DATE '2026-04-30', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (5,  2026, 5,  DATE '2026-05-01', DATE '2026-05-31', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (6,  2026, 6,  DATE '2026-06-01', DATE '2026-06-30', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (7,  2026, 7,  DATE '2026-07-01', DATE '2026-07-31', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (8,  2026, 8,  DATE '2026-08-01', DATE '2026-08-31', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (9,  2026, 9,  DATE '2026-09-01', DATE '2026-09-30', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (10, 2026, 10, DATE '2026-10-01', DATE '2026-10-31', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (11, 2026, 11, DATE '2026-11-01', DATE '2026-11-30', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (12, 2026, 12, DATE '2026-12-01', DATE '2026-12-31', 'OPEN', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0);

-- =====================================================
-- 4. 기본 사용자 (개발용 — BCrypt 해시는 모두 "password1!")
--    실제 배포 전 교체 필요
-- =====================================================
INSERT INTO users (id, email, password, name, department_id, role, status, created_at, created_by, updated_at, updated_by) VALUES
  (1, 'admin@arca.local',    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '관리자',       2, 'ADMIN',      'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (2, 'approver@arca.local', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '김결재',       2, 'APPROVER',   'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  (3, 'user@arca.local',     '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '이사원',       3, 'USER',       'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0);
