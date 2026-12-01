-- Purpose: Least-privilege DB roles (splitbill_ro, splitbill_rw) | Caller: Manual DBA run | Deps: V1 schema | Public API: Roles/grants | Side Effects: Creates roles & revokes PUBLIC CREATE
--
-- NOTE: Replace placeholder passwords before running in any non-local environment.

BEGIN;

-- Harden default PUBLIC schema privileges
REVOKE CREATE ON SCHEMA public FROM PUBLIC;

-- 1. Read-only / Legacy reporting role (SELECT only, zero write capability)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'splitbill_ro') THEN
        CREATE ROLE splitbill_ro NOINHERIT LOGIN PASSWORD 'change_me_readonly_pass';
    END IF;
END $$;

GRANT CONNECT ON DATABASE splitbill TO splitbill_ro;
GRANT USAGE ON SCHEMA public TO splitbill_ro;
GRANT SELECT ON
    users,
    bill_groups,
    participants,
    expenses,
    expense_splits,
    payments,
    idempotency_records,
    transaction_callbacks
TO splitbill_ro;

-- 2. Transactional application role (append-only on financial ledger tables: NO UPDATE/DELETE on expenses, expense_splits, payments)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'splitbill_rw') THEN
        CREATE ROLE splitbill_rw NOINHERIT LOGIN PASSWORD 'change_me_writer_pass';
    END IF;
END $$;

GRANT CONNECT ON DATABASE splitbill TO splitbill_rw;
GRANT USAGE ON SCHEMA public TO splitbill_rw;

-- Immutable / append-only financial tables: SELECT + INSERT only (enforces audit integrity at DB level)
GRANT SELECT, INSERT ON
    users,
    bill_groups,
    participants,
    expenses,
    expense_splits,
    payments,
    idempotency_records
TO splitbill_rw;

-- Outbox table requires UPDATE solely to transition delivery status (PENDING -> DELIVERED / FAILED)
GRANT SELECT, INSERT, UPDATE ON
    transaction_callbacks
TO splitbill_rw;

COMMIT;
