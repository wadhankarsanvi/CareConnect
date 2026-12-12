-- Transaction-local context helpers + Row Level Security + append-only triggers.

-- Grant USAGE on private solely so RLS policies evaluated as careconnect_app can invoke these helpers;
-- careconnect_app has zero table privileges in schema private.
GRANT USAGE ON SCHEMA private TO careconnect_app;

CREATE OR REPLACE FUNCTION private.current_user_id()
RETURNS UUID LANGUAGE sql STABLE AS $$
  SELECT nullif(current_setting('app.user_id', true), '')::uuid;
$$;

CREATE OR REPLACE FUNCTION private.current_department_id()
RETURNS UUID LANGUAGE sql STABLE AS $$
  SELECT nullif(current_setting('app.department_id', true), '')::uuid;
$$;

CREATE OR REPLACE FUNCTION private.current_role()
RETURNS TEXT LANGUAGE sql STABLE AS $$
  SELECT nullif(current_setting('app.role', true), '');
$$;

GRANT EXECUTE ON FUNCTION private.current_user_id(), private.current_department_id(), private.current_role() TO careconnect_app;

-- Note on unauthenticated / bootstrap queries:
-- DataSeeder and AuthService.login / JwtAuthFilter query public.users and public.departments before an
-- AuthUser principal exists, and login writes to public.audit_logs. Those tables intentionally do not
-- enable RLS; audit_logs is protected by append-only privileges and the trigger below.

-- Enable and force RLS on core workflow tables
ALTER TABLE public.cases ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.cases FORCE ROW LEVEL SECURITY;

ALTER TABLE public.tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.tasks FORCE ROW LEVEL SECURITY;

ALTER TABLE public.task_field_snapshots ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.task_field_snapshots FORCE ROW LEVEL SECURITY;

ALTER TABLE public.consent_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.consent_records FORCE ROW LEVEL SECURITY;

-- cases policies
CREATE POLICY cases_student_select ON public.cases
  FOR SELECT USING (student_id = private.current_user_id());

CREATE POLICY cases_student_insert ON public.cases
  FOR INSERT WITH CHECK (student_id = private.current_user_id());

CREATE POLICY cases_staff_ops_select ON public.cases
  FOR SELECT USING (private.current_role() IN ('COORDINATOR', 'SUPERVISOR', 'IDENTITY_OFFICER'));

CREATE POLICY cases_coordinator_update ON public.cases
  FOR UPDATE USING (private.current_role() = 'COORDINATOR');

-- STAFF may read/update case status when recomputing status after updating an approved task in their department
CREATE POLICY cases_dept_staff_recompute ON public.cases
  FOR ALL USING (
    private.current_role() = 'STAFF'
    AND EXISTS (
      SELECT 1 FROM public.tasks t
      WHERE t.case_id = cases.id
        AND t.department_id = private.current_department_id()
        AND t.approved_snapshot_version IS NOT NULL
    )
  );

-- tasks policies
CREATE POLICY tasks_staff_select ON public.tasks
  FOR SELECT USING (
    private.current_role() = 'STAFF'
    AND department_id = private.current_department_id()
    AND approved_snapshot_version IS NOT NULL
  );

CREATE POLICY tasks_staff_update ON public.tasks
  FOR UPDATE USING (
    private.current_role() = 'STAFF'
    AND department_id = private.current_department_id()
    AND approved_snapshot_version IS NOT NULL
  );

CREATE POLICY tasks_coordinator_all ON public.tasks
  FOR ALL USING (private.current_role() = 'COORDINATOR')
  WITH CHECK (private.current_role() = 'COORDINATOR');

CREATE POLICY tasks_supervisor_select ON public.tasks
  FOR SELECT USING (private.current_role() = 'SUPERVISOR');

CREATE POLICY tasks_student_own ON public.tasks
  FOR ALL USING (
    private.current_role() = 'STUDENT'
    AND EXISTS (
      SELECT 1 FROM public.cases c
      WHERE c.id = tasks.case_id AND c.student_id = private.current_user_id()
    )
  );

-- task_field_snapshots policies: follow parent task's visibility
CREATE POLICY snapshots_via_task_select ON public.task_field_snapshots
  FOR SELECT USING (
    EXISTS (SELECT 1 FROM public.tasks t WHERE t.id = task_field_snapshots.task_id)
  );

CREATE POLICY snapshots_coordinator_insert ON public.task_field_snapshots
  FOR INSERT WITH CHECK (
    private.current_role() = 'COORDINATOR'
    AND EXISTS (SELECT 1 FROM public.tasks t WHERE t.id = task_field_snapshots.task_id)
  );

-- consent_records policies
CREATE POLICY consent_student_select ON public.consent_records
  FOR SELECT USING (student_id = private.current_user_id());

CREATE POLICY consent_student_insert ON public.consent_records
  FOR INSERT WITH CHECK (student_id = private.current_user_id());

CREATE POLICY consent_staff_select ON public.consent_records
  FOR SELECT USING (
    private.current_role() = 'STAFF'
    AND EXISTS (
      SELECT 1 FROM public.tasks t
      WHERE t.id = consent_records.task_id
        AND t.department_id = private.current_department_id()
        AND t.approved_snapshot_version IS NOT NULL
    )
  );

CREATE POLICY consent_coord_sup_select ON public.consent_records
  FOR SELECT USING (private.current_role() IN ('COORDINATOR', 'SUPERVISOR'));

-- Append-only triggers on consent_records and audit_logs
CREATE OR REPLACE FUNCTION private.prevent_mutation()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
  RAISE EXCEPTION '% is append-only (% is not permitted)', TG_TABLE_NAME, TG_OP;
END;
$$;

CREATE TRIGGER trg_consent_records_immutable
  BEFORE UPDATE OR DELETE ON public.consent_records
  FOR EACH ROW EXECUTE FUNCTION private.prevent_mutation();

CREATE TRIGGER trg_audit_logs_immutable
  BEFORE UPDATE OR DELETE ON public.audit_logs
  FOR EACH ROW EXECUTE FUNCTION private.prevent_mutation();
