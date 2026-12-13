# CareConnect — Track 03: Joined-Up Case Management

Privacy-first student-support coordination. A student raises **one** case, a care coordinator splits it into
department tasks, the student approves sharing **per task, per field**, and each department sees only what was
approved. Supervisors monitor workload and SLA breaches; sensitive actions are audited.

**Stack:** React 18 + Vite + Tailwind · Spring Boot 3.3 (Java 21) · PostgreSQL (Supabase) · Flyway · JWT

---

## Build status: ~70% complete

| Area | Status |
|---|---|
| Flyway schema (public / identity / private schemas, all core tables, indexes) | ✅ Done |
| JWT auth, BCrypt, role-based endpoint security, server-derived role & department | ✅ Done |
| Seeded synthetic demo users + departments | ✅ Done |
| Student: create case, list/view own cases (ownership enforced, 404 concealment) | ✅ Done |
| Coordinator: case queue, split into tasks, field allowlist, versioned field snapshots + SHA-256 hash | ✅ Done |
| Consent engine: approve / decline with snapshot-version check (409 on stale), withdraw → revoke | ✅ Done |
| Office: department-scoped queue, approved-field-only DTO, status transitions, optimistic locking | ✅ Done |
| Consent re-validated on every office read/write (latest consent record must match approved version) | ✅ Done |
| Supervisor overview: counts by status/department, overdue list (metadata only) | ✅ Done |
| Audit events written for login, case, task, consent, view, denied access, status change | ✅ Done |
| Basic `GET /audit/events` API | ✅ Done |
| Frontend: login, role layout, student dashboard + consent cards, new case, case detail + withdraw, coordinator queue + split UI, office queue + detail, supervisor dashboard | ✅ Done |
| Notifications and structured, privacy-preserving staff ↔ student requests | ✅ Done |
| Waiting-on-student status with paused SLA and supervisor count | ✅ Done |
| Field request → new snapshot → fresh student consent | ✅ Done |
| Identity workflow (tables exist) + screens | ⏳ Remaining |
| Coordinator edits a task → new snapshot version → fresh consent | ✅ Done |
| AI task suggestions (allowlisted, schema-validated) | ⏳ Remaining |
| Audit log screen + filters | ⏳ Remaining |
| DB roles (migrator/app) + RLS policies + transaction-local context | ✅ Done |
| Automated restricted-role workflow tests (requests, re-consent, withdrawal, SLA, privacy) | ✅ Done |
| Deployment config (Render / Vercel / Supabase), admin screen, polish | ⏳ Remaining |

Use **`PROMPTS.md`** with Cursor or Antigravity to finish the remaining work, in order.

---

## Run locally

**Prerequisites:** Java 21, Maven 3.9+, Node 18+, and either Docker (local Postgres) or a Supabase project.

```bash
# 1. Database (or point DATABASE_URL at Supabase with ?sslmode=require)
docker compose up -d

# 2. Backend  -> http://localhost:8080   (Flyway migrates, demo data seeds on first run)
cd backend
mvn spring-boot:run

# 3. Frontend -> http://localhost:5173   (Vite proxies /api to :8080)
cd ../frontend
npm install
npm run dev
```

Using Supabase instead of Docker: set `DATABASE_URL=jdbc:postgresql://<host>:5432/postgres?sslmode=require`,
`DATABASE_MIGRATOR_USERNAME`, `DATABASE_MIGRATOR_PASSWORD` (for Flyway migrations), and
`DATABASE_USERNAME=careconnect_app`, `DATABASE_PASSWORD` (for the restricted runtime role; see `backend/.env.example`).
Use the session pooler or direct connection, not the transaction pooler.

### Demo accounts (password `Password123!`, synthetic data only)

| Email | Role |
|---|---|
| student@uni.edu / student2@uni.edu | Student |
| coordinator@uni.edu | Care coordinator |
| fees@uni.edu | Staff — Fees & Finance |
| academic@uni.edu | Staff — Academic Office |
| accommodation@uni.edu | Staff — Accommodation |
| supervisor@uni.edu | Supervisor |
| identity@uni.edu | Identity officer |
| admin@uni.edu | Admin |

### Demo script

1. **Student** → New request (fee/registration issue).
2. **Coordinator** → Review → add a FEES task (fields: caseCode, feeTerm, issueSummary) and an ACADEMIC task.
3. **Student** → dashboard shows two consent cards with the exact fields → approve FEES and ACADEMIC.
4. **Fees staff** → sees only the FEES task and approved fields → mark in progress → create a VISIT_INVITE with up to three proposed times.
5. **Supervisor** → see the task counted as waiting on the student; its SLA pauses while it waits.
6. **Student** → dashboard or case detail → open Action needed → choose a proposed visit time. The task resumes and the Fees team is notified.
7. **Fees staff** → review the response and set an outcome (APPROVED, DECLINED, EXTENDED, or NO_ACTION).
8. **Student** → see the outcome in request history. Withdraw consent; DONE remains DONE, but Fees staff can no longer read the task or its fields.
9. **Withdraw at an active stage** → repeat on a separate approved task while it is OPEN or IN_PROGRESS; it becomes REVOKED and any pending requests are cancelled.
10. **Academic staff** → opening the withdrawn ACADEMIC task URL directly returns "Task not available" (404).

`backend/api-tests.http` has the same flow as raw API calls.

---

## Project layout

```
backend/   Spring Boot modular monolith
  src/main/java/com/careconnect/
    config/    SecurityConfig, DataSeeder
    security/  JwtService, JwtAuthFilter, AuthUser
    domain/    JPA entities + enums
    repo/      Spring Data repositories
    dto/       Dtos (all request/response records)
    service/   Auth, Case, Task, Consent, Office, Supervisor, Audit
    web/       REST controllers (/api/v1/...)
  src/main/resources/db/migration/V1__core_schema.sql
frontend/  React + Vite + Tailwind
  src/api, src/auth, src/components, src/pages/{student,coordinator,office,supervisor}
```

## Security model (implemented)

- Browser never talks to Postgres; Spring Boot is the only API.
- Role and department are loaded from the DB on **every** request — never from the client or the JWT claims.
- Cross-boundary access returns **404** (concealment) and writes a `TASK_ACCESS_DENIED` audit event.
- Office reads require: own department, task status visible, `approved_snapshot_version` set, **and** the latest
  consent record being an `APPROVE` for that exact version.
- Withdrawal nulls the approved version (fields become unreadable) and revokes unfinished tasks; DONE stays DONE.
- `consent_records` and `audit_logs` are append-only at both the DB privilege level and via `BEFORE UPDATE OR DELETE` triggers.
- Flyway runs as the migrator role (`DATABASE_MIGRATOR_USERNAME`); the runtime app connects as `careconnect_app` (`NOBYPASSRLS`) with `RequestContextDbInterceptor` binding `app.user_id`, `app.department_id`, and `app.role` per transaction for PostgreSQL RLS policies.
