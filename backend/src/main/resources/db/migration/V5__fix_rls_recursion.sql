-- Break RLS policy recursion between public.cases and public.tasks.
CREATE OR REPLACE FUNCTION private.staff_has_approved_task_for_case(p_case_id UUID)
RETURNS BOOLEAN LANGUAGE sql STABLE SECURITY DEFINER AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.tasks t
    WHERE t.case_id = p_case_id
      AND t.department_id = private.current_department_id()
      AND t.approved_snapshot_version IS NOT NULL
  );
$$;

GRANT EXECUTE ON FUNCTION private.staff_has_approved_task_for_case(UUID) TO careconnect_app;

DROP POLICY IF EXISTS cases_dept_staff_recompute ON public.cases;
CREATE POLICY cases_dept_staff_recompute ON public.cases
  FOR ALL USING (
    private.current_role() = 'STAFF'
    AND private.staff_has_approved_task_for_case(cases.id)
  );
