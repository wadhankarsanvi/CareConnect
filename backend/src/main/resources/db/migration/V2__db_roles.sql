-- Database role separation: careconnect_app is the restricted runtime role (no DDL, no table ownership, NOBYPASSRLS).
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'careconnect_app') THEN
    CREATE ROLE careconnect_app LOGIN NOBYPASSRLS PASSWORD '${app_db_password}';
  END IF;
END $$;

GRANT USAGE ON SCHEMA public TO careconnect_app;

-- Workflow tables: read/write as permitted by RLS
GRANT SELECT, INSERT, UPDATE ON
  public.departments,
  public.users,
  public.cases,
  public.tasks,
  public.task_field_snapshots,
  public.notifications
TO careconnect_app;

-- Append-only tables: no UPDATE or DELETE privileges
GRANT SELECT, INSERT ON
  public.consent_records,
  public.audit_logs
TO careconnect_app;

-- No table access to schema private
REVOKE ALL ON SCHEMA private FROM PUBLIC, careconnect_app;

-- Identity schema: careconnect_app is the single runtime role for the Spring Boot app, so it needs
-- INSERT on student_mappings (written during CaseService.create) and SELECT/INSERT/UPDATE on
-- identity_access_requests (coordinator requests + identity officer decisions). Access is gated by
-- @PreAuthorize and IdentityService ownership/time-window checks.
GRANT USAGE ON SCHEMA identity TO careconnect_app;
GRANT SELECT, INSERT ON identity.student_mappings TO careconnect_app;
GRANT SELECT, INSERT, UPDATE ON identity.identity_access_requests TO careconnect_app;
