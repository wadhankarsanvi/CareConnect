-- Structured, privacy-preserving requests and responses.
ALTER TABLE public.tasks
  ADD COLUMN waiting_since TIMESTAMPTZ,
  ADD COLUMN paused_seconds BIGINT NOT NULL DEFAULT 0;

CREATE TABLE public.task_requests (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  task_id         UUID NOT NULL REFERENCES public.tasks(id),
  type            VARCHAR(30) NOT NULL CHECK (type IN ('INFO_REQUEST', 'VISIT_INVITE', 'FIELD_REQUEST', 'OUTCOME')),
  body            VARCHAR(500) NOT NULL CHECK (char_length(body) <= 500),
  office_location VARCHAR(120),
  proposed_slots  JSONB,
  status          VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                  CHECK (status IN ('PENDING', 'ANSWERED', 'CANCELLED', 'EXPIRED')),
  created_by      UUID NOT NULL REFERENCES public.users(id),
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at      TIMESTAMPTZ NOT NULL,
  CHECK (proposed_slots IS NULL OR
         (jsonb_typeof(proposed_slots) = 'array' AND jsonb_array_length(proposed_slots) <= 3))
);

CREATE TABLE public.task_responses (
  id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  request_id  UUID NOT NULL REFERENCES public.task_requests(id),
  student_id  UUID NOT NULL REFERENCES public.users(id),
  kind        VARCHAR(20) NOT NULL CHECK (kind IN ('REPLY', 'SLOT_CHOSEN', 'SLOT_DECLINED', 'ACKNOWLEDGED')),
  body        VARCHAR(500) CHECK (body IS NULL OR char_length(body) <= 500),
  chosen_slot TIMESTAMPTZ,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK ((kind = 'SLOT_CHOSEN' AND chosen_slot IS NOT NULL) OR
         (kind <> 'SLOT_CHOSEN' AND chosen_slot IS NULL))
);

CREATE INDEX idx_task_requests_task_created ON public.task_requests(task_id, created_at);
CREATE INDEX idx_task_requests_pending_expiry ON public.task_requests(expires_at)
  WHERE status = 'PENDING';
CREATE INDEX idx_task_responses_request_created ON public.task_responses(request_id, created_at);

REVOKE UPDATE ON public.cases FROM careconnect_app;
GRANT UPDATE (status, updated_at) ON public.cases TO careconnect_app;
GRANT SELECT, INSERT, UPDATE ON public.task_requests TO careconnect_app;
GRANT SELECT, INSERT ON public.task_responses TO careconnect_app;

-- A student may only update the derived workflow status on their own case.
CREATE POLICY cases_student_status_update ON public.cases
  FOR UPDATE USING (
    private.current_role() = 'STUDENT'
    AND student_id = private.current_user_id()
  )
  WITH CHECK (
    private.current_role() = 'STUDENT'
    AND student_id = private.current_user_id()
  );

-- Staff may add a new proposed snapshot only while they still have valid consent.
CREATE POLICY snapshots_staff_insert ON public.task_field_snapshots
  FOR INSERT WITH CHECK (
    private.current_role() = 'STAFF'
    AND EXISTS (
      SELECT 1 FROM public.tasks t
      WHERE t.id = task_field_snapshots.task_id
        AND t.department_id = private.current_department_id()
        AND t.approved_snapshot_version IS NOT NULL
    )
  );

CREATE POLICY tasks_staff_request_fields ON public.tasks
  FOR UPDATE USING (
    private.current_role() = 'STAFF'
    AND department_id = private.current_department_id()
    AND approved_snapshot_version IS NOT NULL
  )
  WITH CHECK (
    private.current_role() = 'STAFF'
    AND department_id = private.current_department_id()
  );

ALTER TABLE public.task_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.task_requests FORCE ROW LEVEL SECURITY;
ALTER TABLE public.task_responses ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.task_responses FORCE ROW LEVEL SECURITY;

CREATE POLICY task_requests_student_select ON public.task_requests
  FOR SELECT USING (
    EXISTS (
      SELECT 1 FROM public.tasks t
      JOIN public.cases c ON c.id = t.case_id
      WHERE t.id = task_requests.task_id
        AND c.student_id = private.current_user_id()
    )
  );

CREATE POLICY task_requests_staff_select ON public.task_requests
  FOR SELECT USING (
    EXISTS (
      SELECT 1 FROM public.tasks t
      WHERE t.id = task_requests.task_id
        AND t.department_id = private.current_department_id()
        AND t.approved_snapshot_version IS NOT NULL
        AND t.status <> 'REVOKED'
    )
  );

CREATE POLICY task_requests_coordinator_select ON public.task_requests
  FOR SELECT USING (private.current_role() = 'COORDINATOR');

CREATE POLICY task_requests_staff_insert ON public.task_requests
  FOR INSERT WITH CHECK (
    created_by = private.current_user_id()
    AND EXISTS (
      SELECT 1 FROM public.tasks t
      WHERE t.id = task_requests.task_id
        AND t.department_id = private.current_department_id()
        AND t.approved_snapshot_version IS NOT NULL
        AND t.status NOT IN ('REVOKED', 'DECLINED', 'DONE')
    )
  );

CREATE POLICY task_requests_staff_update ON public.task_requests
  FOR UPDATE USING (
    EXISTS (
      SELECT 1 FROM public.tasks t
      WHERE t.id = task_requests.task_id
        AND t.department_id = private.current_department_id()
        AND t.approved_snapshot_version IS NOT NULL
        AND t.status <> 'REVOKED'
    )
  )
  WITH CHECK (
    EXISTS (
      SELECT 1 FROM public.tasks t
      WHERE t.id = task_requests.task_id
        AND t.department_id = private.current_department_id()
        AND t.approved_snapshot_version IS NOT NULL
        AND t.status <> 'REVOKED'
    )
  );

CREATE POLICY task_requests_student_update ON public.task_requests
  FOR UPDATE USING (
    status = 'PENDING'
    AND EXISTS (
      SELECT 1 FROM public.tasks t
      JOIN public.cases c ON c.id = t.case_id
      WHERE t.id = task_requests.task_id
        AND c.student_id = private.current_user_id()
    )
  )
  WITH CHECK (
    status IN ('ANSWERED', 'CANCELLED')
    AND EXISTS (
      SELECT 1 FROM public.tasks t
      JOIN public.cases c ON c.id = t.case_id
      WHERE t.id = task_requests.task_id
        AND c.student_id = private.current_user_id()
    )
  );

-- The expiry worker can only move already-expired pending rows to EXPIRED.
CREATE POLICY task_requests_expiry_update ON public.task_requests
  FOR UPDATE USING (status = 'PENDING' AND expires_at <= now())
  WITH CHECK (status = 'EXPIRED');

CREATE POLICY task_responses_student_select ON public.task_responses
  FOR SELECT USING (
    student_id = private.current_user_id()
    AND EXISTS (
      SELECT 1 FROM public.task_requests r
      JOIN public.tasks t ON t.id = r.task_id
      JOIN public.cases c ON c.id = t.case_id
      WHERE r.id = task_responses.request_id
        AND c.student_id = private.current_user_id()
    )
  );

CREATE POLICY task_responses_staff_select ON public.task_responses
  FOR SELECT USING (
    EXISTS (
      SELECT 1 FROM public.task_requests r
      JOIN public.tasks t ON t.id = r.task_id
      WHERE r.id = task_responses.request_id
        AND t.department_id = private.current_department_id()
        AND t.approved_snapshot_version IS NOT NULL
        AND t.status <> 'REVOKED'
    )
  );

CREATE POLICY task_responses_student_insert ON public.task_responses
  FOR INSERT WITH CHECK (
    student_id = private.current_user_id()
    AND EXISTS (
      SELECT 1 FROM public.task_requests r
      JOIN public.tasks t ON t.id = r.task_id
      JOIN public.cases c ON c.id = t.case_id
      WHERE r.id = task_responses.request_id
        AND c.student_id = private.current_user_id()
        AND r.status = 'PENDING'
        AND r.expires_at > now()
        AND t.status NOT IN ('REVOKED', 'DECLINED', 'DONE')
    )
  );

CREATE OR REPLACE FUNCTION private.update_task_waiting_clock()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
  paused_for BIGINT;
BEGIN
  IF NEW.status = 'WAITING_ON_STUDENT' AND OLD.status <> 'WAITING_ON_STUDENT' THEN
    NEW.waiting_since := now();
  ELSIF OLD.status = 'WAITING_ON_STUDENT' AND NEW.status <> 'WAITING_ON_STUDENT' THEN
    paused_for := GREATEST(0, floor(extract(epoch FROM (now() - OLD.waiting_since)))::BIGINT);
    NEW.paused_seconds := OLD.paused_seconds + paused_for;
    NEW.waiting_since := NULL;
    IF NEW.due_at IS NOT NULL THEN
      NEW.due_at := NEW.due_at + make_interval(secs => paused_for);
    END IF;
  END IF;
  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_tasks_waiting_clock
  BEFORE UPDATE OF status ON public.tasks
  FOR EACH ROW EXECUTE FUNCTION private.update_task_waiting_clock();

CREATE OR REPLACE FUNCTION private.protect_task_responses()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
  request_row public.task_requests%ROWTYPE;
BEGIN
  IF TG_OP <> 'INSERT' THEN
    RAISE EXCEPTION 'task_responses is append-only';
  END IF;

  SELECT * INTO request_row FROM public.task_requests WHERE id = NEW.request_id FOR UPDATE;
  IF NOT FOUND OR request_row.status <> 'PENDING' OR request_row.expires_at <= now() THEN
    RAISE EXCEPTION 'task request is not open for responses';
  END IF;

  IF NEW.kind = 'SLOT_CHOSEN'
     AND NOT EXISTS (
       SELECT 1 FROM jsonb_array_elements_text(request_row.proposed_slots) AS slot(value)
       WHERE slot.value::timestamptz = NEW.chosen_slot
     ) THEN
    RAISE EXCEPTION 'chosen slot was not proposed';
  END IF;

  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_task_responses_append_only
  BEFORE INSERT OR UPDATE OR DELETE ON public.task_responses
  FOR EACH ROW EXECUTE FUNCTION private.protect_task_responses();

CREATE OR REPLACE FUNCTION private.answer_task_request_after_response()
RETURNS TRIGGER LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public AS $$
BEGIN
  UPDATE public.task_requests SET status = 'ANSWERED' WHERE id = NEW.request_id AND status = 'PENDING';
  UPDATE public.tasks t
     SET status = 'IN_PROGRESS'
   WHERE t.id = (SELECT task_id FROM public.task_requests WHERE id = NEW.request_id)
     AND t.status IN ('OPEN', 'WAITING_ON_STUDENT');
  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_task_response_answers_request
  AFTER INSERT ON public.task_responses
  FOR EACH ROW EXECUTE FUNCTION private.answer_task_request_after_response();

CREATE OR REPLACE FUNCTION private.cancel_requests_after_withdrawal()
RETURNS TRIGGER LANGUAGE plpgsql SECURITY DEFINER
SET search_path = pg_catalog, public AS $$
BEGIN
  IF NEW.decision = 'WITHDRAW' THEN
    UPDATE public.task_requests
       SET status = 'CANCELLED'
     WHERE task_id = NEW.task_id AND status = 'PENDING';
  ELSIF NEW.decision = 'APPROVE' THEN
    UPDATE public.task_requests r
       SET status = 'ANSWERED'
      FROM public.tasks t
     WHERE r.task_id = NEW.task_id
       AND t.id = r.task_id
       AND r.type = 'FIELD_REQUEST'
       AND r.status = 'PENDING'
       AND NEW.version = t.current_snapshot_version;
  END IF;
  RETURN NEW;
END;
$$;

CREATE TRIGGER trg_consent_records_request_state
  AFTER INSERT ON public.consent_records
  FOR EACH ROW EXECUTE FUNCTION private.cancel_requests_after_withdrawal();

GRANT USAGE ON SCHEMA private TO careconnect_app;
GRANT EXECUTE ON FUNCTION private.update_task_waiting_clock(),
  private.protect_task_responses(),
  private.answer_task_request_after_response(),
  private.cancel_requests_after_withdrawal() TO careconnect_app;
