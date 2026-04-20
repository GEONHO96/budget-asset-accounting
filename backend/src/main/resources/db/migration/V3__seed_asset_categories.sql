-- =============================================================================
-- Arca — V3 seed asset categories + add gain-on-disposal account
-- =============================================================================

-- 유형자산처분이익 계정 (M6 자산 처분 시 처분가 > 장부가 케이스용)
INSERT INTO accounts (id, code, name, account_type, normal_balance, parent_id, level, is_leaf, status, created_at, created_by, updated_at, updated_by) VALUES
  (26, '420100', '유형자산처분이익', 'REVENUE', 'CREDIT', 15, 2, TRUE, 'ACTIVE', CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0);

-- 자산분류 시드
--   default_useful_life_months / default_depreciation_method 는 엔티티 생성 시
--   오버라이드 가능한 기본값.
--   FK 3종 세트(자산계정, 감가상각비, 감가상각누계액)는 분류별로 다르게 지정.
INSERT INTO asset_categories (
    id, code, name, asset_type, default_useful_life_months, default_depreciation_method,
    asset_account_id, depreciation_expense_account_id, accumulated_depreciation_account_id,
    created_at, created_by, updated_at, updated_by) VALUES
  -- 비품 (유형자산, 5년 정액법)
  (1, 'TANG-01', '비품',      'TANGIBLE',   60,  'STRAIGHT_LINE', 6,  24, 7,  CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  -- 건물 (유형자산, 20년 정액법) — 별도 계정 없으므로 M6에선 미사용 예시
  (2, 'TANG-02', '건물',      'TANGIBLE',   240, 'STRAIGHT_LINE', 6,  24, 7,  CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  -- 소프트웨어 (무형자산, 5년 정액법)
  (3, 'INTG-01', '소프트웨어', 'INTANGIBLE', 60,  'STRAIGHT_LINE', 8,  24, 9,  CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0),
  -- 라이선스 (무형자산, 3년 정액법)
  (4, 'INTG-02', '라이선스',   'INTANGIBLE', 36,  'STRAIGHT_LINE', 8,  24, 9,  CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0);
