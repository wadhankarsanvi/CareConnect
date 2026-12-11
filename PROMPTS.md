# Prompts to finish CareConnect (remaining ~30%)

Paste **Prompt 0** first in every new Cursor / Antigravity chat, then paste **one** numbered prompt at a time.
Run the app and check each step before moving on. Recommended order: 1 → 2 → 3 → 4 → 5 → 6 → 7 → 8 → 9.

---

## Prompt 0 — Project context (paste first, every session)

```
You are working on CareConnect, a privacy-first university student-support coordination platform
(Hackathon Track 03: Joined-Up Case Management). Read README.md first.

Stack: backend/ = Spring Boot 3.3, Java 21, Spring Security + JWT (jjwt 0.12), Spring Data JPA, Flyway,
PostgreSQL (Supabase). frontend/ = React 18 + Vite + Tailwind 3 + React Router 6 + Axios + lucide-react.

Existing conventions you MUST follow:
- Package layout: com.careconnect.{config,security,domain,repo,dto,service,web,common}.
- All DTOs are Java records inside dto/Dtos.java. Never return JPA entities from controllers.
- Controllers are thin; business rules live in services annotated @Transactional.
- The authenticated user is injected with @AuthenticationPrincipal AuthUser me (id, email, role, departmentId),
  loaded from the DB by JwtAuthFilter. NEVER trust role/department/studentId from a request body.
- Errors: throw ApiException.badRequest/notFound/conflict/unauthorized. Use 404 (not 403) to conceal
  resources across ownership or department boundaries.
- Every sensitive action calls AuditService.log(actorId, ACTION, targetType, targetId, metadata).
  Metadata must never contain passwords, tokens, free-text summaries or personal details.
- Schema changes ONLY via new Flyway files in backend/src/main/resources/db/migration (V2__, V3__ ...).
  Never edit V1__core_schema.sql. Hibernate ddl-auto is "none".
- Frontend: use src/api/client.js (axios with token), errorMessage(), and components in
  src/components/ui.jsx (StatusBadge, PageHeader, Spinner, ErrorBox, Empty, FieldTable, fmtDate).
  Tailwind utility classes .btn-primary .btn-green .btn-ghost .btn-danger .input .label .card are defined in index.css.
- Route guards in App.jsx are UX only; the backend must enforce every permission.
- Only synthetic demo data. Keep changes minimal and consistent with existing code.
When done, list every file you created or changed and how to test the change manually.
```

---

## Prompt 1 — In-app notifications

```
Implement the in-app notifications module.

Backend:
1. Create service/NotificationService.java with notify(UUID recipientId, String type, UUID referenceId, String message)
   using the existing Notification entity and NotificationRepository. Messages must be generic and must NOT include
   department-specific sensitive details (e.g. "A department needs your approval to share information for case CC-XXXX").
2. Trigger notifications:
   - TaskService.createTasks -> student: type CONSENT_REQUIRED (replace the TODO comment there).
   - ConsentService.decide APPROVE -> all STAFF users of the task's department: type TASK_ASSIGNED
     (add UserRepository.findByRoleAndDepartmentIdAndActiveTrue).
   - OfficeService.updateStatus to DONE -> student: TASK_COMPLETED.
   - ConsentService.withdraw -> department staff: TASK_REVOKED (no field values in the message).
3. Add NotificationController under /api/v1/notifications (any authenticated user, only their own rows):
   GET / (latest 50), GET /unread-count, POST /{id}/read, POST /read-all. Reading someone else's id -> 404.
   Add the needed DTO record (NotificationDto) to Dtos.java and permit the path in SecurityConfig (authenticated()).

Frontend:
4. Add a bell icon in components/Layout.jsx with an unread badge (poll /notifications/unread-count every 30s)
   and a dropdown listing notifications; clicking one marks it read and navigates by type:
   CONSENT_REQUIRED -> /student/dashboard, TASK_ASSIGNED/TASK_REVOKED -> /office/tasks, TASK_COMPLETED -> /student/dashboard.
```

---

## Prompt 2 — Identity workflow (restricted identity lookup)

```
Implement the restricted identity workflow using the existing tables identity.student_mappings and
identity.identity_access_requests (see V1__core_schema.sql).

Backend:
1. Entities in domain/: StudentMapping (@Table(schema="identity", name="student_mappings")) and
   IdentityAccessRequest (@Table(schema="identity", name="identity_access_requests")), plus repositories.
2. In CaseService.create also insert a StudentMapping (student_ref = case code, identity_key = the student's email).
   This mapping must NEVER be returned by any existing endpoint.
3. New IdentityService + IdentityController under /api/v1/identity:
   - POST /requests (COORDINATOR only): { caseId, reason (min 20 chars) } -> PENDING request. Audit IDENTITY_REQUESTED.
   - GET /requests (IDENTITY_OFFICER: all PENDING first; COORDINATOR: only their own).
   - POST /requests/{id}/decision (IDENTITY_OFFICER only): { decision: APPROVE|REJECT }. Requester cannot approve
     their own request. Audit IDENTITY_APPROVED / IDENTITY_REJECTED.
   - GET /requests/{id}/identity (COORDINATOR, own request only): returns identity_key ONLY if status is APPROVED and
     decided less than 24 hours ago; otherwise 403 and audit IDENTITY_LOOKUP_DENIED. Successful reads audit IDENTITY_REVEALED.
   Use method-level @PreAuthorize for the role split (method security is already enabled).

Frontend:
4. Replace the Placeholder route /identity/requests with an IdentityQueue page (identity officer: approve/reject with
   reason shown) and /identity/requests/:requestId detail.
5. In coordinator/CaseSplit.jsx add a small "Request identity" panel (reason textarea) and show request status;
   when approved show a "Reveal identity" button that calls the identity endpoint and displays the result.
6. Add 'Identity requests' to the IDENTITY_OFFICER nav (already present) and show coordinator requests in CaseSplit.
```

---

## Prompt 3 — Editing a task forces fresh consent (snapshot re-versioning)

```
Implement coordinator edits of a task's shared fields with mandatory re-consent.

Backend:
1. Add PATCH /api/v1/coordinator/tasks/{taskId} with body { purpose?, requestedFields, fieldValues } (record
   UpdateTaskFieldsRequest in Dtos.java).
2. In TaskService.updateTaskFields:
   - Reject if task status is DONE, DECLINED or REVOKED (400).
   - Rebuild values with the existing buildFieldValues(...). If the content hash equals the current snapshot's hash
     and purpose is unchanged, return without changes.
   - Otherwise: newVersion = currentSnapshotVersion + 1, save a new TaskFieldSnapshot, set currentSnapshotVersion,
     set approvedSnapshotVersion = null and status = AWAITING_CONSENT (the department loses access until the student
     approves the new version). Audit TASK_FIELDS_CHANGED with { fromVersion, toVersion }.
   - Notify the student (CONSENT_REQUIRED) if Prompt 1 is done.
3. The student consent card already sends snapshotVersion; a stale version must return 409 (already implemented) —
   make the frontend show "The sharing details changed, reloading…" and reload pending tasks on 409.

Frontend:
4. In coordinator/CaseSplit.jsx, make each existing task row expandable with an "Edit shared fields" form
   (reuse the field checkbox UI) that calls the PATCH endpoint; show a warning that the student must re-approve.
```

---

## Prompt 4 — AI-assisted task suggestions (optional, human-confirmed)

```
Implement POST /api/v1/coordinator/ai/task-suggestions.

Backend:
1. Config: app.ai.api-key=${AI_API_KEY:}, app.ai.model=${AI_MODEL:claude-sonnet-4-5}, app.ai.enabled derived from key
   presence. Call the Anthropic Messages API (https://api.anthropic.com/v1/messages, header x-api-key,
   anthropic-version: 2023-06-01) with Spring's RestClient, 10 s timeout.
2. Request body: { caseId }. Send ONLY the case category and a minimised summary (trim to 600 chars, strip emails
   and phone numbers with regex). Never send identity mappings, notes or student ids.
3. System prompt: return ONLY JSON matching
   {"suggestions":[{"departmentCode":"","taskType":"","purpose":"","requestedFields":[""]}]}
   and include the allowlists: department codes from DepartmentRepository, fields from TaskService.ALLOWED_FIELDS.
4. Parse with Jackson; strip ``` fences. Validate every suggestion: unknown department or field -> drop that suggestion
   (log a warning count, no exception); taskType uppercase [A-Z_]{3,60}; max 5 suggestions.
5. The endpoint only RETURNS suggestions. It must not create tasks, approve consent or change data.
   Audit AI_SUGGESTIONS_GENERATED with { count }. If disabled or the provider fails, return 503 with
   "AI suggestions unavailable — create tasks manually."

Frontend:
6. In coordinator/CaseSplit.jsx enable the "Suggest tasks with AI" button: call the endpoint and append each
   suggestion as a pre-filled draft task the coordinator can edit or delete before pressing "Create tasks".
   Show a clear label "AI draft — review before creating". Show the 503 message without breaking the manual flow.
```

---

## Prompt 5 — Audit log screen

```
Build the audit log feature.

Backend:
1. Replace the simple GET /api/v1/audit/events in SupervisorController with a dedicated AuditController + query
   in AuditService supporting filters: action, targetType, targetId, actorId, from, to (ISO instants), page, size
   (max 100). Use a JPA Specification or JPQL with optional params. Return { items, page, size, total }.
   Include actorEmail and actorRole in each item (join users). Keep access to SUPERVISOR and ADMIN.
2. Audit reads of the audit log itself (AUDIT_VIEWED, metadata = the filters only).

Frontend:
3. Replace the /audit Placeholder with pages/audit/AuditLog.jsx: filter bar (action select, target id, date range),
   paginated table (time, actor, role, action, target, metadata as compact JSON), and a colour per action family
   (CONSENT_*, TASK_*, IDENTITY_*, LOGIN). Add an "Export CSV" button that exports the current page client-side.
```

---

## Prompt 6 — Database hardening: roles, RLS, append-only consent

```
Add database-level protections as new Flyway migrations. Do not edit V1.

1. V2__db_roles.sql: create role careconnect_app (LOGIN, NOBYPASSRLS, no table ownership) if not exists — password
   via placeholder ${app_db_password} configured with spring.flyway.placeholders. Grant USAGE on schema public,
   SELECT/INSERT/UPDATE on workflow tables, SELECT/INSERT only on consent_records, audit_logs (no UPDATE/DELETE),
   no access to schema private, and SELECT/INSERT/UPDATE on identity tables only (document why).
2. V3__rls.sql:
   - private.current_user_id() / private.current_department_id() / private.current_role() reading
     current_setting('app.user_id', true) etc.
   - ENABLE + FORCE ROW LEVEL SECURITY on cases, tasks, task_field_snapshots, consent_records.
   - Policies: students see cases where student_id = current user; STAFF see tasks where department_id = current
     department AND approved_snapshot_version IS NOT NULL; COORDINATOR/SUPERVISOR see all tasks; snapshots follow
     their task's visibility.
   - Trigger on consent_records and audit_logs that raises an exception on UPDATE or DELETE.
3. Backend: add a RequestContextDbInterceptor — at the start of each @Transactional service call run
   SELECT set_config('app.user_id', ?, true), set_config('app.department_id', ?, true), set_config('app.role', ?, true)
   from the AuthUser (use a Spring AOP @Around on @Transactional service methods or a custom TransactionSynchronization).
   Values come only from the authenticated principal.
4. application.yml: Flyway uses DATABASE_MIGRATOR_USERNAME/PASSWORD (spring.flyway.user/password); the app datasource
   uses the restricted careconnect_app role. Update README and backend/.env.example.
5. The DataSeeder and login lookup run without a user context — add a narrowly-scoped policy or SECURITY DEFINER
   function for login lookup by email and seeding, and explain it in comments.
```

---

## Prompt 7 — Automated tests for the acceptance criteria

```
Add backend integration tests with Testcontainers PostgreSQL (add org.testcontainers:postgresql and
junit-jupiter test dependencies + @ServiceConnection). Use MockMvc and real JWTs obtained via /auth/login with
the seeded demo users. Create src/test/java/com/careconnect/AcceptanceTest.java covering:

1. Student creates a case -> 201 and linked to that student.
2. student2 requests student's case id -> 404.
3. Coordinator splits a case -> tasks are AWAITING_CONSENT.
4. Fees staff GET task before consent -> 404.
5. Student approves FEES only -> fees staff sees it; academic staff cannot see the FEES task; fees staff cannot open the ACADEMIC task (404).
6. Fees staff response contains ONLY the approved field keys.
7. Request body containing "departmentId"/"studentId" is ignored.
8. Consent with wrong snapshotVersion -> 409.
9. Withdraw -> task REVOKED, subsequent office GET and PATCH -> 404.
10. Invalid status transition DONE -> OPEN -> 400.
11. Audit events exist for CASE_CREATED, CONSENT_APPROVE, TASK_ACCESS_DENIED, and metadata contains no "summary".
12. Coordinator calling /api/v1/office/tasks -> 403; no token -> 401.
Also add a frontend smoke check: `npm run build` must pass. Fix any bugs the tests reveal and report them.
```

---

## Prompt 8 — Deployment (Supabase + Render + Vercel)

```
Prepare deployment:
1. backend/Dockerfile: multi-stage (maven:3.9-eclipse-temurin-21 build, eclipse-temurin:21-jre runtime),
   non-root user, EXPOSE 8080, JAVA_OPTS for container memory.
2. render.yaml at repo root: a web service from backend/Dockerfile with env vars DATABASE_URL, DATABASE_USERNAME,
   DATABASE_PASSWORD, JWT_SECRET (generateValue), FRONTEND_ORIGIN, SEED_DEMO_DATA, AI_API_KEY; health check /api/v1/health.
3. frontend/vercel.json with SPA rewrite of all routes to /index.html. VITE_API_BASE_URL points at the Render URL.
4. Add Spring Boot actuator only for health if needed, or keep /api/v1/health.
5. Add a DEPLOYMENT.md: Supabase project setup, which connection string to use from Render (session pooler,
   sslmode=require), running migrations with the migrator role, creating careconnect_app, CORS origin, and a
   post-deploy checklist that runs the README demo script against the deployed URLs.
6. Add a GitHub Actions workflow .github/workflows/ci.yml: backend `mvn -B verify`, frontend `npm ci && npm run build`.
```

---

## Prompt 9 — Supervisor scoping, escalation, admin and UI polish

```
Finish the remaining product features and polish:
1. Supervisor scoping: add table supervisor_departments (V4 migration) and limit SupervisorService.overview and
   overdue lists to the supervisor's assigned departments; seed supervisor@uni.edu with FEES and ACADEMIC.
2. Escalation: POST /api/v1/supervisor/tasks/{id}/escalate { note } -> audit TASK_ESCALATED and notify the department
   staff; show an "Escalate" button on overdue items in pages/supervisor/Overview.jsx.
3. Admin page (/admin, ADMIN only): list users and departments, activate/deactivate users, create demo staff users
   with a department. Admin must have no access to snapshots or case summaries.
4. UI polish: replace window.confirm in student CaseDetail with an in-page confirmation modal; add toasts for success;
   add loading skeletons; make all tables usable on mobile; add an empty-state illustration for queues; add a
   "how your data is shared" explainer on the student dashboard.
5. Student case timeline: on student CaseDetail show a timeline built from a new endpoint
   GET /api/v1/student/cases/{id}/timeline (case created, tasks created, decisions, status changes) using audit
   events filtered to that case's tasks — show only event types and department names, never staff notes.
```
