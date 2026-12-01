-- Purpose: Least-privilege DB roles (splitbill_ro, splitbill_rw) | Caller: Manual DBA run | Deps: V1 schema | Public API: Roles/grants | Side Effects: Creates roles & revokes PUBLIC CREATE

BEGIN;

REVOKE CREATE ON SCHEMA public FROM PUBLIC;

-- Read-only / legacy reporting role (SELECT only)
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
    transaction_callbacks,
    audit_logs
TO splitbill_ro;

-- Transactional writer role (append-only on financial & audit tables)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'splitbill_rw') THEN
        CREATE ROLE splitbill_rw NOINHERIT LOGIN PASSWORD 'change_me_writer_pass';
    END IF;
END $$;

GRANT CONNECT ON DATABASE splitbill TO splitbill_rw;
GRANT USAGE ON SCHEMA public TO splitbill_rw;

GRANT SELECT, INSERT ON
    users,
    bill_groups,
    participants,
    expenses,
    expense_splits,
    payments,
    idempotency_records,
    audit_logs
TO splitbill_rw;

-- UPDATE granted only on outbox status transitions
GRANT SELECT, INSERT, UPDATE ON
    transaction_callbacks
TO splitbill_rw;

COMMIT;
