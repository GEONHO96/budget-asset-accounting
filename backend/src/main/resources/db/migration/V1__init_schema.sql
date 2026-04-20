-- =============================================================================
-- Arca — V1 initial schema
-- ERD reference: docs/erd/README.md
--
-- 원칙
--   1) 금액은 BIGINT (원 단위 정수) — 반올림 버그 차단
--   2) 복식부기는 voucher_lines의 CHECK 제약으로 스키마 레벨 강제
--   3) 하드 삭제 금지 — status 컬럼으로 soft delete
--   4) audit 컬럼(created_*, updated_*)은 모든 테이블 공통. FK는 걸지 않음
--      (순환 의존 회피 + 성능)
-- =============================================================================

-- =====================================================
-- 1. 공통 마스터
-- =====================================================

CREATE TABLE departments (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    code               VARCHAR(20)  NOT NULL,
    name               VARCHAR(100) NOT NULL,
    parent_id          BIGINT,
    cost_center        VARCHAR(20),
    status             VARCHAR(20)  NOT NULL,
    created_at         TIMESTAMP    NOT NULL,
    created_by         BIGINT       NOT NULL,
    updated_at         TIMESTAMP    NOT NULL,
    updated_by         BIGINT       NOT NULL,
    CONSTRAINT pk_departments PRIMARY KEY (id),
    CONSTRAINT uk_departments_code UNIQUE (code),
    CONSTRAINT fk_departments_parent FOREIGN KEY (parent_id) REFERENCES departments (id)
);

CREATE TABLE users (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    email              VARCHAR(100)  NOT NULL,
    password           VARCHAR(100)  NOT NULL,
    name               VARCHAR(50)   NOT NULL,
    department_id      BIGINT,
    role               VARCHAR(20)   NOT NULL,
    status             VARCHAR(20)   NOT NULL,
    created_at         TIMESTAMP     NOT NULL,
    created_by         BIGINT        NOT NULL,
    updated_at         TIMESTAMP     NOT NULL,
    updated_by         BIGINT        NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT fk_users_dept FOREIGN KEY (department_id) REFERENCES departments (id)
);

CREATE TABLE accounts (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    code               VARCHAR(20)   NOT NULL,
    name               VARCHAR(100)  NOT NULL,
    account_type       VARCHAR(20)   NOT NULL,
    normal_balance     VARCHAR(10)   NOT NULL,
    parent_id          BIGINT,
    level              INT           NOT NULL,
    is_leaf            BOOLEAN       NOT NULL,
    status             VARCHAR(20)   NOT NULL,
    created_at         TIMESTAMP     NOT NULL,
    created_by         BIGINT        NOT NULL,
    updated_at         TIMESTAMP     NOT NULL,
    updated_by         BIGINT        NOT NULL,
    CONSTRAINT pk_accounts PRIMARY KEY (id),
    CONSTRAINT uk_accounts_code UNIQUE (code),
    CONSTRAINT fk_accounts_parent FOREIGN KEY (parent_id) REFERENCES accounts (id),
    CONSTRAINT ck_accounts_type CHECK (account_type IN ('ASSET','LIABILITY','EQUITY','REVENUE','EXPENSE')),
    CONSTRAINT ck_accounts_normal_balance CHECK (normal_balance IN ('DEBIT','CREDIT'))
);

CREATE TABLE fiscal_periods (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    fiscal_year        INT         NOT NULL,
    period_month       INT         NOT NULL,
    start_date         DATE        NOT NULL,
    end_date           DATE        NOT NULL,
    status             VARCHAR(20) NOT NULL,
    closed_at          TIMESTAMP,
    locked_at          TIMESTAMP,
    created_at         TIMESTAMP   NOT NULL,
    created_by         BIGINT      NOT NULL,
    updated_at         TIMESTAMP   NOT NULL,
    updated_by         BIGINT      NOT NULL,
    CONSTRAINT pk_fiscal_periods PRIMARY KEY (id),
    CONSTRAINT uk_fiscal_periods_year_month UNIQUE (fiscal_year, period_month),
    CONSTRAINT ck_fiscal_periods_month CHECK (period_month BETWEEN 1 AND 12),
    CONSTRAINT ck_fiscal_periods_status CHECK (status IN ('OPEN','CLOSED','LOCKED'))
);

CREATE TABLE vendors (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    biz_no             VARCHAR(20),
    name               VARCHAR(200) NOT NULL,
    representative     VARCHAR(50),
    contact            VARCHAR(50),
    status             VARCHAR(20)  NOT NULL,
    created_at         TIMESTAMP    NOT NULL,
    created_by         BIGINT       NOT NULL,
    updated_at         TIMESTAMP    NOT NULL,
    updated_by         BIGINT       NOT NULL,
    CONSTRAINT pk_vendors PRIMARY KEY (id),
    CONSTRAINT uk_vendors_biz_no UNIQUE (biz_no)
);

-- =====================================================
-- 2. 예산
-- =====================================================

CREATE TABLE budgets (
    id                       BIGINT      NOT NULL AUTO_INCREMENT,
    fiscal_year              INT         NOT NULL,
    period_month             INT         NOT NULL,
    department_id            BIGINT      NOT NULL,
    account_id               BIGINT      NOT NULL,
    initial_amount_minor     BIGINT      NOT NULL,
    adjusted_amount_minor    BIGINT      NOT NULL,
    executed_amount_minor    BIGINT      NOT NULL DEFAULT 0,
    committed_amount_minor   BIGINT      NOT NULL DEFAULT 0,
    status                   VARCHAR(20) NOT NULL,
    created_at               TIMESTAMP   NOT NULL,
    created_by               BIGINT      NOT NULL,
    updated_at               TIMESTAMP   NOT NULL,
    updated_by               BIGINT      NOT NULL,
    CONSTRAINT pk_budgets PRIMARY KEY (id),
    CONSTRAINT uk_budgets_key UNIQUE (fiscal_year, period_month, department_id, account_id),
    CONSTRAINT fk_budgets_dept FOREIGN KEY (department_id) REFERENCES departments (id),
    CONSTRAINT fk_budgets_account FOREIGN KEY (account_id) REFERENCES accounts (id),
    CONSTRAINT ck_budgets_status CHECK (status IN ('DRAFT','CONFIRMED','FROZEN')),
    CONSTRAINT ck_budgets_not_overspent CHECK (executed_amount_minor + committed_amount_minor <= adjusted_amount_minor)
);

CREATE TABLE budget_adjustments (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    adjustment_type    VARCHAR(20)  NOT NULL,
    from_budget_id     BIGINT,
    to_budget_id       BIGINT,
    amount_minor       BIGINT       NOT NULL,
    reason             VARCHAR(500) NOT NULL,
    requested_by       BIGINT       NOT NULL,
    approved_by        BIGINT,
    approved_at        TIMESTAMP,
    status             VARCHAR(20)  NOT NULL,
    created_at         TIMESTAMP    NOT NULL,
    created_by         BIGINT       NOT NULL,
    updated_at         TIMESTAMP    NOT NULL,
    updated_by         BIGINT       NOT NULL,
    CONSTRAINT pk_budget_adjustments PRIMARY KEY (id),
    CONSTRAINT fk_badj_from FOREIGN KEY (from_budget_id) REFERENCES budgets (id),
    CONSTRAINT fk_badj_to FOREIGN KEY (to_budget_id) REFERENCES budgets (id),
    CONSTRAINT ck_badj_type CHECK (adjustment_type IN ('INCREASE','DECREASE','TRANSFER')),
    CONSTRAINT ck_badj_status CHECK (status IN ('PENDING','APPROVED','REJECTED'))
);

-- =====================================================
-- 3. 집행
-- =====================================================

CREATE TABLE expenditures (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    doc_no              VARCHAR(30)  NOT NULL,
    title               VARCHAR(200) NOT NULL,
    department_id       BIGINT       NOT NULL,
    drafter_id          BIGINT       NOT NULL,
    vendor_id           BIGINT,
    total_amount_minor  BIGINT       NOT NULL,
    payment_due_date    DATE,
    status              VARCHAR(20)  NOT NULL,
    submitted_at        TIMESTAMP,
    posted_voucher_id   BIGINT,
    created_at          TIMESTAMP    NOT NULL,
    created_by          BIGINT       NOT NULL,
    updated_at          TIMESTAMP    NOT NULL,
    updated_by          BIGINT       NOT NULL,
    CONSTRAINT pk_expenditures PRIMARY KEY (id),
    CONSTRAINT uk_expenditures_doc_no UNIQUE (doc_no),
    CONSTRAINT fk_exp_dept FOREIGN KEY (department_id) REFERENCES departments (id),
    CONSTRAINT fk_exp_drafter FOREIGN KEY (drafter_id) REFERENCES users (id),
    CONSTRAINT fk_exp_vendor FOREIGN KEY (vendor_id) REFERENCES vendors (id),
    CONSTRAINT ck_exp_status CHECK (status IN ('DRAFT','PENDING','APPROVED','REJECTED','EXECUTED','CANCELED'))
);

CREATE INDEX ix_exp_drafter_status ON expenditures (drafter_id, status, submitted_at);

CREATE TABLE expenditure_lines (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    expenditure_id     BIGINT       NOT NULL,
    line_no            INT          NOT NULL,
    account_id         BIGINT       NOT NULL,
    department_id      BIGINT,
    amount_minor       BIGINT       NOT NULL,
    description        VARCHAR(500),
    created_at         TIMESTAMP    NOT NULL,
    created_by         BIGINT       NOT NULL,
    updated_at         TIMESTAMP    NOT NULL,
    updated_by         BIGINT       NOT NULL,
    CONSTRAINT pk_exp_lines PRIMARY KEY (id),
    CONSTRAINT uk_exp_lines_line UNIQUE (expenditure_id, line_no),
    CONSTRAINT fk_expline_exp FOREIGN KEY (expenditure_id) REFERENCES expenditures (id),
    CONSTRAINT fk_expline_account FOREIGN KEY (account_id) REFERENCES accounts (id),
    CONSTRAINT fk_expline_dept FOREIGN KEY (department_id) REFERENCES departments (id)
);

CREATE TABLE expenditure_approvals (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    expenditure_id     BIGINT       NOT NULL,
    approver_id        BIGINT       NOT NULL,
    order_no           INT          NOT NULL,
    action             VARCHAR(20),
    comment            VARCHAR(500),
    acted_at           TIMESTAMP,
    created_at         TIMESTAMP    NOT NULL,
    created_by         BIGINT       NOT NULL,
    updated_at         TIMESTAMP    NOT NULL,
    updated_by         BIGINT       NOT NULL,
    CONSTRAINT pk_exp_approvals PRIMARY KEY (id),
    CONSTRAINT uk_exp_approvals_order UNIQUE (expenditure_id, order_no),
    CONSTRAINT fk_expapp_exp FOREIGN KEY (expenditure_id) REFERENCES expenditures (id),
    CONSTRAINT fk_expapp_approver FOREIGN KEY (approver_id) REFERENCES users (id),
    CONSTRAINT ck_expapp_action CHECK (action IS NULL OR action IN ('APPROVE','REJECT','PENDING'))
);

-- =====================================================
-- 4. 자산
-- =====================================================

CREATE TABLE asset_categories (
    id                                    BIGINT       NOT NULL AUTO_INCREMENT,
    code                                  VARCHAR(20)  NOT NULL,
    name                                  VARCHAR(100) NOT NULL,
    asset_type                            VARCHAR(20)  NOT NULL,
    default_useful_life_months            INT          NOT NULL,
    default_depreciation_method           VARCHAR(20)  NOT NULL,
    asset_account_id                      BIGINT       NOT NULL,
    depreciation_expense_account_id       BIGINT       NOT NULL,
    accumulated_depreciation_account_id   BIGINT       NOT NULL,
    created_at                            TIMESTAMP    NOT NULL,
    created_by                            BIGINT       NOT NULL,
    updated_at                            TIMESTAMP    NOT NULL,
    updated_by                            BIGINT       NOT NULL,
    CONSTRAINT pk_asset_categories PRIMARY KEY (id),
    CONSTRAINT uk_asset_categories_code UNIQUE (code),
    CONSTRAINT fk_ac_asset_acct FOREIGN KEY (asset_account_id) REFERENCES accounts (id),
    CONSTRAINT fk_ac_depexp_acct FOREIGN KEY (depreciation_expense_account_id) REFERENCES accounts (id),
    CONSTRAINT fk_ac_accdep_acct FOREIGN KEY (accumulated_depreciation_account_id) REFERENCES accounts (id),
    CONSTRAINT ck_ac_type CHECK (asset_type IN ('TANGIBLE','INTANGIBLE')),
    CONSTRAINT ck_ac_dep_method CHECK (default_depreciation_method IN ('STRAIGHT_LINE','DECLINING_BALANCE'))
);

CREATE TABLE assets (
    id                                BIGINT       NOT NULL AUTO_INCREMENT,
    asset_no                          VARCHAR(30)  NOT NULL,
    name                              VARCHAR(200) NOT NULL,
    category_id                       BIGINT       NOT NULL,
    department_id                     BIGINT       NOT NULL,
    acquisition_date                  DATE         NOT NULL,
    acquisition_cost_minor            BIGINT       NOT NULL,
    residual_value_minor              BIGINT       NOT NULL DEFAULT 0,
    useful_life_months                INT          NOT NULL,
    depreciation_method               VARCHAR(20)  NOT NULL,
    accumulated_depreciation_minor    BIGINT       NOT NULL DEFAULT 0,
    book_value_minor                  BIGINT       NOT NULL,
    status                            VARCHAR(20)  NOT NULL,
    source_expenditure_id             BIGINT,
    created_at                        TIMESTAMP    NOT NULL,
    created_by                        BIGINT       NOT NULL,
    updated_at                        TIMESTAMP    NOT NULL,
    updated_by                        BIGINT       NOT NULL,
    CONSTRAINT pk_assets PRIMARY KEY (id),
    CONSTRAINT uk_assets_asset_no UNIQUE (asset_no),
    CONSTRAINT fk_assets_category FOREIGN KEY (category_id) REFERENCES asset_categories (id),
    CONSTRAINT fk_assets_dept FOREIGN KEY (department_id) REFERENCES departments (id),
    CONSTRAINT fk_assets_src_exp FOREIGN KEY (source_expenditure_id) REFERENCES expenditures (id),
    CONSTRAINT ck_assets_status CHECK (status IN ('ACTIVE','FULLY_DEPRECIATED','DISPOSED','IMPAIRED')),
    CONSTRAINT ck_assets_dep_method CHECK (depreciation_method IN ('STRAIGHT_LINE','DECLINING_BALANCE')),
    CONSTRAINT ck_assets_book_value CHECK (book_value_minor >= residual_value_minor)
);

CREATE TABLE depreciation_entries (
    id                          BIGINT    NOT NULL AUTO_INCREMENT,
    asset_id                    BIGINT    NOT NULL,
    period_id                   BIGINT    NOT NULL,
    depreciation_amount_minor   BIGINT    NOT NULL,
    accumulated_after_minor     BIGINT    NOT NULL,
    book_value_after_minor      BIGINT    NOT NULL,
    posted_voucher_id           BIGINT,
    created_at                  TIMESTAMP NOT NULL,
    created_by                  BIGINT    NOT NULL,
    updated_at                  TIMESTAMP NOT NULL,
    updated_by                  BIGINT    NOT NULL,
    CONSTRAINT pk_dep_entries PRIMARY KEY (id),
    CONSTRAINT uk_dep_entries_asset_period UNIQUE (asset_id, period_id),
    CONSTRAINT fk_dep_asset FOREIGN KEY (asset_id) REFERENCES assets (id),
    CONSTRAINT fk_dep_period FOREIGN KEY (period_id) REFERENCES fiscal_periods (id)
);

CREATE TABLE asset_disposals (
    id                       BIGINT       NOT NULL AUTO_INCREMENT,
    asset_id                 BIGINT       NOT NULL,
    disposal_date            DATE         NOT NULL,
    disposal_type            VARCHAR(20)  NOT NULL,
    disposal_amount_minor    BIGINT       NOT NULL DEFAULT 0,
    gain_loss_minor          BIGINT       NOT NULL,
    reason                   VARCHAR(500),
    posted_voucher_id        BIGINT,
    created_at               TIMESTAMP    NOT NULL,
    created_by               BIGINT       NOT NULL,
    updated_at               TIMESTAMP    NOT NULL,
    updated_by               BIGINT       NOT NULL,
    CONSTRAINT pk_asset_disposals PRIMARY KEY (id),
    CONSTRAINT uk_asset_disposals_asset UNIQUE (asset_id),
    CONSTRAINT fk_disp_asset FOREIGN KEY (asset_id) REFERENCES assets (id),
    CONSTRAINT ck_disp_type CHECK (disposal_type IN ('SALE','SCRAP','DONATION'))
);

-- =====================================================
-- 5. 전표·원장
-- =====================================================

CREATE TABLE vouchers (
    id                        BIGINT       NOT NULL AUTO_INCREMENT,
    voucher_no                VARCHAR(30)  NOT NULL,
    period_id                 BIGINT       NOT NULL,
    voucher_date              DATE         NOT NULL,
    source_type               VARCHAR(30)  NOT NULL,
    source_id                 BIGINT,
    description               VARCHAR(500),
    total_debit_minor         BIGINT       NOT NULL,
    total_credit_minor        BIGINT       NOT NULL,
    status                    VARCHAR(20)  NOT NULL,
    posted_at                 TIMESTAMP,
    posted_by                 BIGINT,
    reverses_voucher_id       BIGINT,
    reversed_by_voucher_id    BIGINT,
    created_at                TIMESTAMP    NOT NULL,
    created_by                BIGINT       NOT NULL,
    updated_at                TIMESTAMP    NOT NULL,
    updated_by                BIGINT       NOT NULL,
    CONSTRAINT pk_vouchers PRIMARY KEY (id),
    CONSTRAINT uk_vouchers_no UNIQUE (voucher_no),
    CONSTRAINT fk_vch_period FOREIGN KEY (period_id) REFERENCES fiscal_periods (id),
    CONSTRAINT fk_vch_posted_by FOREIGN KEY (posted_by) REFERENCES users (id),
    CONSTRAINT fk_vch_reverses FOREIGN KEY (reverses_voucher_id) REFERENCES vouchers (id),
    CONSTRAINT fk_vch_reversed_by FOREIGN KEY (reversed_by_voucher_id) REFERENCES vouchers (id),
    CONSTRAINT ck_vch_source_type CHECK (source_type IN ('EXPENDITURE','DEPRECIATION','DISPOSAL','BUDGET_TRANSFER','MANUAL','CLOSING')),
    CONSTRAINT ck_vch_status CHECK (status IN ('DRAFT','POSTED','REVERSED')),
    CONSTRAINT ck_vch_balanced CHECK (total_debit_minor = total_credit_minor)
);

CREATE INDEX ix_vouchers_period_status ON vouchers (period_id, status);

CREATE TABLE voucher_lines (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    voucher_id         BIGINT       NOT NULL,
    line_no            INT          NOT NULL,
    account_id         BIGINT       NOT NULL,
    department_id      BIGINT,
    debit_minor        BIGINT       NOT NULL DEFAULT 0,
    credit_minor       BIGINT       NOT NULL DEFAULT 0,
    description        VARCHAR(500),
    created_at         TIMESTAMP    NOT NULL,
    created_by         BIGINT       NOT NULL,
    updated_at         TIMESTAMP    NOT NULL,
    updated_by         BIGINT       NOT NULL,
    CONSTRAINT pk_voucher_lines PRIMARY KEY (id),
    CONSTRAINT uk_voucher_lines_line UNIQUE (voucher_id, line_no),
    CONSTRAINT fk_vline_voucher FOREIGN KEY (voucher_id) REFERENCES vouchers (id),
    CONSTRAINT fk_vline_account FOREIGN KEY (account_id) REFERENCES accounts (id),
    CONSTRAINT fk_vline_dept FOREIGN KEY (department_id) REFERENCES departments (id),
    CONSTRAINT ck_vline_debit_xor_credit CHECK (
        (debit_minor > 0 AND credit_minor = 0) OR
        (debit_minor = 0 AND credit_minor > 0)
    )
);

CREATE INDEX ix_voucher_lines_account ON voucher_lines (account_id, voucher_id);

CREATE TABLE trial_balance_snapshots (
    id                      BIGINT       NOT NULL AUTO_INCREMENT,
    period_id               BIGINT       NOT NULL,
    account_id              BIGINT       NOT NULL,
    department_id           BIGINT,
    opening_balance_minor   BIGINT       NOT NULL,
    debit_sum_minor         BIGINT       NOT NULL,
    credit_sum_minor        BIGINT       NOT NULL,
    closing_balance_minor   BIGINT       NOT NULL,
    generated_at            TIMESTAMP    NOT NULL,
    created_at              TIMESTAMP    NOT NULL,
    created_by              BIGINT       NOT NULL,
    updated_at              TIMESTAMP    NOT NULL,
    updated_by              BIGINT       NOT NULL,
    CONSTRAINT pk_tb_snapshots PRIMARY KEY (id),
    CONSTRAINT uk_tb_snapshots UNIQUE (period_id, account_id, department_id),
    CONSTRAINT fk_tb_period FOREIGN KEY (period_id) REFERENCES fiscal_periods (id),
    CONSTRAINT fk_tb_account FOREIGN KEY (account_id) REFERENCES accounts (id),
    CONSTRAINT fk_tb_dept FOREIGN KEY (department_id) REFERENCES departments (id)
);

-- =====================================================
-- 6. 시스템 시드
--    Auditing 주체가 될 SYSTEM 사용자(id=0) 최소 시드
--    실제 사용자/부서/계정 시드는 별도 V2 migration에서 로드
-- =====================================================

-- 시스템 사용자: audit 컬럼의 기본 주체. 로그인 비활성.
INSERT INTO users (id, email, password, name, role, status, created_at, created_by, updated_at, updated_by)
VALUES (0, 'system@arca.local', 'N/A', 'SYSTEM', 'ADMIN', 'INACTIVE',
        CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0);
