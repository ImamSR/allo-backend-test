<!-- Purpose: Submission README with setup, curl examples, personalization, and design trade-off | Caller: Reviewers & developers | Deps: Docker Compose, PostgreSQL, Vault, Maven | Public API: Runbook & API docs | Side Effects: None. -->
# Allo Bank Split Bill REST API

Production-grade **Split Bill REST API** built with **Java 21 (21.0.13+)**, **Spring Boot 3.4**, **Maven**, **PostgreSQL**, and **HashiCorp Vault** using a pragmatic **Domain-Driven Design (DDD)** architecture.

---

## Personalization

- **GitHub Username**: `imamsr`
- **Calculated `service_charge_pct`**: **9%** (computed dynamically in code from lowercase ASCII sum: `105+109+97+109+115+114 = 649`, `649 % 10 = 9`)
- **`service_charge_amount`**: `9%` applied to total group expenses (`BigDecimal`, scale 2, `HALF_UP`), returned in every settlement response.

---

## Key Engineering Highlights

- **Pragmatic DDD**: Pure Java `domain/` (zero Spring/JPA imports), use-case driven `application/`, adapter-based `infrastructure/`, and validated metadata `api/`.
- **Monetary Precision**: Strict `BigDecimal` (`NUMERIC(19, 2)`, `HALF_UP`), deterministic cent-remainder distribution on `EQUAL` and `PERCENTAGE` splits, ISO-4217 `{"value", "currency"}` payloads, and `use-big-decimal-for-floats: true`.
- **Financial & OWASP Controls**:
  - **Auth + BOLA (API1)**: BCrypt-12 password hashing + stateless HS256 JWT; every group/transaction endpoint enforces `group.owner_id == auth.user_id`.
  - **Idempotency**: Required `Idempotency-Key` header on mutating financial `POST` endpoints, scoped per user `(user_id, idempotency_key, endpoint)` with SHA-256 payload-hash conflict detection (`422`) and concurrency guard (`409`).
  - **Vault-Backed Signed Callbacks (API7 SSRF-Safe)**: Optional webhook URL per group; HMAC-SHA256 signing secrets are stored exclusively in **HashiCorp Vault KV v2** (never in PostgreSQL). Callbacks enqueue atomically via the transactional outbox (`transaction_callbacks`), validate DNS against private/loopback IPs, disable HTTP redirects, and retry with exponential backoff.
  - **Least-Privilege DB Roles**: Manual migrations separate `splitbill_rw` (append-only `SELECT, INSERT` on financial & audit tables; `UPDATE` restricted to `transaction_callbacks`) from `splitbill_ro` (read-only/legacy reporting).
  - **Audit Trail & Metadata Envelope**: Uniform `{ "meta": { "code", "message", "request_id", "timestamp" }, "data": ... }` contract across all endpoints + append-only `audit_logs`.

---

## Build & Run

### 1. Run Unit Tests
```bash
./mvnw test
```

### 2. Start PostgreSQL (`:9999`) & Run Migrations Manually
```bash
docker compose -f docker-compose.db.yml up -d

# Apply schema & least-privilege roles (splitbill_rw, splitbill_ro)
docker exec -i splitbill-db psql -U postgres -d splitbill < db/migration/V1__init_schema.sql
docker exec -i splitbill-db psql -U postgres -d splitbill < db/migration/V2__db_roles_and_privileges.sql
```

### 3. Start HashiCorp Vault (`:8200`)
```bash
docker compose -f docker-compose.vault.yml up -d
```

### 4. Build & Start Split Bill Service (`:4110`)
```bash
docker compose -f docker-compose.service.yml up -d --build
```
*(Or build standalone with `docker build -t split-bill-api .` and pass `SPRING_DATASOURCE_*` / `APP_VAULT_*` env vars on port `4110`.)*

---

## Example `curl` Commands

### 1. Register Account
```bash
curl -s -X POST http://localhost:4110/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"imamsr","password":"SecurePassword123"}' | jq
```

### 2. Login & Capture JWT
```bash
TOKEN=$(curl -s -X POST http://localhost:4110/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"imamsr","password":"SecurePassword123"}' | jq -r '.data.access_token')
```

### 3. Create Bill Group (Idempotent)
```bash
curl -s -X POST http://localhost:4110/api/v1/groups \
  -H "Authorization: Bearer $TOKEN" \
  -H "Idempotency-Key: grp-create-0001" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Bali Trip",
    "currency": "IDR",
    "participants": ["Alice", "Bob", "Charlie"]
  }' | jq
```

### 4. Add Expense (`EQUAL`, `EXACT`, or `PERCENTAGE`)
```bash
curl -s -X POST http://localhost:4110/api/v1/groups/<GROUP_ID>/expenses \
  -H "Authorization: Bearer $TOKEN" \
  -H "Idempotency-Key: exp-add-0001" \
  -H "Content-Type: application/json" \
  -d '{
    "paid_by_participant_id": "<ALICE_ID>",
    "description": "Villa Booking",
    "amount": 300000.00,
    "split_type": "EQUAL"
  }' | jq
```

### 5. Retrieve Settlement Summary (with `service_charge_pct` & `service_charge_amount`)
```bash
curl -s http://localhost:4110/api/v1/groups/<GROUP_ID>/settlement \
  -H "Authorization: Bearer $TOKEN" | jq
```

### 6. Record Settlement Payment (Idempotent)
```bash
curl -s -X POST http://localhost:4110/api/v1/groups/<GROUP_ID>/payments \
  -H "Authorization: Bearer $TOKEN" \
  -H "Idempotency-Key: pay-settle-0001" \
  -H "Content-Type: application/json" \
  -d '{
    "from_participant_id": "<BOB_ID>",
    "to_participant_id": "<ALICE_ID>",
    "amount": 100000.00,
    "note": "Bank transfer"
  }' | jq
```

### 7. Retrieve Immutable Audit Ledger
```bash
curl -s http://localhost:4110/api/v1/groups/<GROUP_ID>/ledger \
  -H "Authorization: Bearer $TOKEN" | jq
```

---

## Submission Question

> **"What was the hardest design decision you made while building this, and what trade-off did you accept?"**

The hardest design decision was enforcing real financial-grade invariants — append-only PostgreSQL ledger tables with least-privilege DB roles, per-user idempotency, BOLA ownership authorization, and Vault-backed transactional outbox callbacks — while keeping the codebase compact enough to read and extend live in an interview. We chose to keep the core domain pure Java (`BigDecimal` value objects, deterministic cent-remainder distribution, and greedy debt minimization) and to store zero secrets in PostgreSQL by delegating callback HMAC keys to HashiCorp Vault KV v2. The main trade-off accepted was requiring a live PostgreSQL instance (via `docker-compose.db.yml` and manual SQL migrations) instead of an embedded H2 fallback, which adds one setup step for local runs in exchange for guaranteeing real PostgreSQL constraints, `NUMERIC(19, 2)` behavior, and DBA-controlled least-privilege roles.
