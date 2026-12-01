-- Purpose: Initial Postgres DDL (9 tables + indexes) | Caller: Manual DBA run | Deps: Postgres 15+ | Public API: Core schema & audit_logs | Side Effects: Creates tables/indexes

BEGIN;

CREATE TABLE IF NOT EXISTS users (
    id            UUID                     PRIMARY KEY,
    username      VARCHAR(64)              NOT NULL,
    password_hash VARCHAR(72)              NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_username UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS bill_groups (
    id                  UUID                     PRIMARY KEY,
    owner_id            UUID                     NOT NULL REFERENCES users (id),
    name                VARCHAR(120)             NOT NULL,
    currency            CHAR(3)                  NOT NULL DEFAULT 'IDR',
    callback_url        VARCHAR(512),
    callback_secret_ref VARCHAR(128),
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_bill_groups_currency CHECK (currency = UPPER(currency))
);
CREATE INDEX IF NOT EXISTS idx_bill_groups_owner
    ON bill_groups (owner_id, id);

CREATE TABLE IF NOT EXISTS participants (
    id         UUID                     PRIMARY KEY,
    group_id   UUID                     NOT NULL REFERENCES bill_groups (id),
    name       VARCHAR(100)             NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_participants_group_name UNIQUE (group_id, name)
);

CREATE TABLE IF NOT EXISTS expenses (
    id                     UUID                     PRIMARY KEY,
    group_id               UUID                     NOT NULL REFERENCES bill_groups (id),
    paid_by_participant_id UUID                     NOT NULL REFERENCES participants (id),
    recorded_by_user_id    UUID                     NOT NULL REFERENCES users (id),
    request_id             VARCHAR(64)              NOT NULL,
    description            VARCHAR(255)             NOT NULL,
    amount                 NUMERIC(19, 2)           NOT NULL,
    split_type             VARCHAR(16)              NOT NULL,
    status                 VARCHAR(16)              NOT NULL DEFAULT 'COMPLETED',
    completed_at           TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_expenses_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_expenses_split_type CHECK (split_type IN ('EQUAL', 'EXACT', 'PERCENTAGE')),
    CONSTRAINT chk_expenses_status CHECK (status IN ('COMPLETED'))
);
CREATE INDEX IF NOT EXISTS idx_expenses_group_created
    ON expenses (group_id, created_at DESC);

CREATE TABLE IF NOT EXISTS expense_splits (
    id               UUID           PRIMARY KEY,
    expense_id       UUID           NOT NULL REFERENCES expenses (id),
    group_id         UUID           NOT NULL REFERENCES bill_groups (id),
    participant_id   UUID           NOT NULL REFERENCES participants (id),
    share_amount     NUMERIC(19, 2) NOT NULL,
    share_percentage NUMERIC(5, 2),
    CONSTRAINT uq_expense_splits_expense_participant UNIQUE (expense_id, participant_id),
    CONSTRAINT chk_expense_splits_amount_non_negative CHECK (share_amount >= 0),
    CONSTRAINT chk_expense_splits_pct_range CHECK (share_percentage IS NULL OR (share_percentage >= 0 AND share_percentage <= 100))
);
CREATE INDEX IF NOT EXISTS idx_expense_splits_group_participant
    ON expense_splits (group_id, participant_id);

CREATE TABLE IF NOT EXISTS payments (
    id                  UUID                     PRIMARY KEY,
    group_id            UUID                     NOT NULL REFERENCES bill_groups (id),
    from_participant_id UUID                     NOT NULL REFERENCES participants (id),
    to_participant_id   UUID                     NOT NULL REFERENCES participants (id),
    recorded_by_user_id UUID                     NOT NULL REFERENCES users (id),
    request_id          VARCHAR(64)              NOT NULL,
    amount              NUMERIC(19, 2)           NOT NULL,
    note                VARCHAR(255),
    status              VARCHAR(16)              NOT NULL DEFAULT 'COMPLETED',
    completed_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_payments_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_payments_distinct_parties CHECK (from_participant_id <> to_participant_id),
    CONSTRAINT chk_payments_status CHECK (status IN ('COMPLETED'))
);
CREATE INDEX IF NOT EXISTS idx_payments_group_created
    ON payments (group_id, created_at DESC);

CREATE TABLE IF NOT EXISTS idempotency_records (
    id              UUID                     PRIMARY KEY,
    user_id         UUID                     NOT NULL REFERENCES users (id),
    idempotency_key VARCHAR(64)              NOT NULL,
    endpoint        VARCHAR(128)             NOT NULL,
    request_hash    CHAR(64)                 NOT NULL,
    response_status SMALLINT                 NOT NULL,
    response_body   TEXT                     NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_idempotency_user_key_endpoint UNIQUE (user_id, idempotency_key, endpoint)
);

CREATE TABLE IF NOT EXISTS transaction_callbacks (
    id               UUID                     PRIMARY KEY,
    group_id         UUID                     NOT NULL REFERENCES bill_groups (id),
    transaction_id   UUID                     NOT NULL,
    event_type       VARCHAR(32)              NOT NULL,
    target_url       VARCHAR(512)             NOT NULL,
    payload          TEXT                     NOT NULL,
    status           VARCHAR(16)              NOT NULL,
    attempt_count    SMALLINT                 NOT NULL DEFAULT 0,
    last_http_status SMALLINT,
    last_error       VARCHAR(255),
    next_retry_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_at     TIMESTAMP WITH TIME ZONE,
    CONSTRAINT chk_callbacks_event_type CHECK (event_type IN ('EXPENSE_RECORDED', 'PAYMENT_RECORDED')),
    CONSTRAINT chk_callbacks_status CHECK (status IN ('PENDING', 'DELIVERED', 'FAILED'))
);
CREATE INDEX IF NOT EXISTS idx_callbacks_status_retry
    ON transaction_callbacks (status, next_retry_at);

CREATE TABLE IF NOT EXISTS audit_logs (
    id            UUID                     PRIMARY KEY,
    request_id    VARCHAR(64)              NOT NULL,
    actor_user_id UUID                     REFERENCES users (id),
    group_id      UUID                     REFERENCES bill_groups (id),
    action        VARCHAR(64)              NOT NULL,
    resource_type VARCHAR(32)              NOT NULL,
    resource_id   UUID,
    outcome       VARCHAR(16)              NOT NULL,
    details       TEXT,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_audit_outcome CHECK (outcome IN ('SUCCESS', 'DENIED', 'FAILED'))
);
CREATE INDEX IF NOT EXISTS idx_audit_logs_group_created
    ON audit_logs (group_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_logs_request
    ON audit_logs (request_id);

COMMIT;
