-- =============================================================================
-- V5 — 이익잉여금 계정 시드
--
-- 연결산 시 수익·비용을 상쇄하고 당기순손익을 대체할 자본 계정이 필요함.
-- 기존 V2 시드의 자본은 자본금(310000) 한 개뿐이라 별도 계정을 추가.
--
-- 이익잉여금: EQUITY 대분류(300000) 아래 중분류 없이 리프로 배치.
-- 실무에선 미처분이익잉여금 등 세분화되지만 M11 범위에선 단일 계정으로 단순화.
-- =============================================================================

INSERT INTO accounts (
    id, code, name, account_type, normal_balance, parent_id, level, is_leaf, status,
    created_at, created_by, updated_at, updated_by
) VALUES (
    320000, '320000', '이익잉여금', 'EQUITY', 'CREDIT', 13, 2, TRUE, 'ACTIVE',
    CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0
);
