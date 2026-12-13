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
       SELECT 1
       FROM jsonb_array_elements(request_row.proposed_slots) AS slot(value)
       WHERE CASE jsonb_typeof(slot.value)
         WHEN 'number' THEN to_timestamp((slot.value #>> '{}')::double precision) = NEW.chosen_slot
         WHEN 'string' THEN (slot.value #>> '{}')::timestamptz = NEW.chosen_slot
         ELSE false
       END
     ) THEN
    RAISE EXCEPTION 'chosen slot was not proposed';
  END IF;

  RETURN NEW;
END;
$$;
