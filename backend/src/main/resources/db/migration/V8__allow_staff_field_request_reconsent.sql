DROP POLICY tasks_staff_update ON public.tasks;
DROP POLICY tasks_staff_request_fields ON public.tasks;

CREATE POLICY tasks_staff_update ON public.tasks
  FOR UPDATE USING (
    private.current_role() = 'STAFF'
    AND department_id = private.current_department_id()
    AND approved_snapshot_version IS NOT NULL
  )
  WITH CHECK (
    private.current_role() = 'STAFF'
    AND department_id = private.current_department_id()
    AND (
      approved_snapshot_version IS NOT NULL
      OR (approved_snapshot_version IS NULL AND status = 'AWAITING_CONSENT')
    )
  );

CREATE POLICY tasks_staff_pending_consent_select ON public.tasks
  FOR SELECT USING (
    private.current_role() = 'STAFF'
    AND department_id = private.current_department_id()
    AND approved_snapshot_version IS NULL
    AND status = 'AWAITING_CONSENT'
  );

DROP POLICY snapshots_via_task_select ON public.task_field_snapshots;
CREATE POLICY snapshots_via_task_select ON public.task_field_snapshots
  FOR SELECT USING (
    EXISTS (
      SELECT 1 FROM public.tasks t
      WHERE t.id = task_field_snapshots.task_id
        AND (
          private.current_role() <> 'STAFF'
          OR (
            t.department_id = private.current_department_id()
            AND t.approved_snapshot_version IS NOT NULL
            AND t.approved_snapshot_version = task_field_snapshots.version
          )
        )
    )
  );
