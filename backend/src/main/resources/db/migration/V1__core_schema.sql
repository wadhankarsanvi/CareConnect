-- CareConnect core schema (public / identity / private)
CREATE SCHEMA IF NOT EXISTS identity;
CREATE SCHEMA IF NOT EXISTS private;

CREATE TABLE departments (
  id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name    VARCHAR(120) NOT NULL,
  code    VARCHAR(40)  NOT NULL UNIQUE,
  active  BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE users (
  id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  email          VARCHAR(255) NOT NULL UNIQUE,
  password_hash  VARCHAR(255) NOT NULL,
  full_name      VARCHAR(120) NOT NULL,
  role           VARCHAR(30)  NOT NULL CHECK (role IN ('STUDENT','COORDINATOR','STAFF','SUPERVISOR','IDENTITY_OFFICER','ADMIN')),
  department_id  UUID REFERENCES departments(id),
  active         BOOLEAN      NOT NULL DEFAULT TRUE,
  created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE cases (
  id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  case_code          VARCHAR(20)  NOT NULL UNIQUE,
  student_id         UUID         NOT NULL REFERENCES users(id),
  category           VARCHAR(40)  NOT NULL,
  summary            TEXT         NOT NULL,
  preferred_contact  VARCHAR(20),
  status             VARCHAR(20)  NOT NULL,
  created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE tasks (
  id                         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  case_id                    UUID        NOT NULL REFERENCES cases(id),
  department_id              UUID        NOT NULL REFERENCES departments(id),
  task_type                  VARCHAR(60) NOT NULL,
  purpose                    TEXT        NOT NULL,
  status                     VARCHAR(30) NOT NULL,
  current_snapshot_version   INT         NOT NULL DEFAULT 1,
  approved_snapshot_version  INT,
  admin_note                 TEXT,
  due_at                     TIMESTAMPTZ,
  created_by                 UUID REFERENCES users(id),
  version                    BIGINT      NOT NULL DEFAULT 0,  -- optimistic locking
  created_at                 TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at                 TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE task_field_snapshots (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  task_id         UUID        NOT NULL REFERENCES tasks(id),
  version         INT         NOT NULL,
  approved_fields JSONB       NOT NULL,
  content_hash    VARCHAR(64) NOT NULL,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (task_id, version)
);

CREATE TABLE consent_records (
  id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  task_id     UUID        NOT NULL REFERENCES tasks(id),
  student_id  UUID        NOT NULL REFERENCES users(id),
  decision    VARCHAR(20) NOT NULL CHECK (decision IN ('APPROVE','DECLINE','WITHDRAW')),
  version     INT         NOT NULL,
  purpose     TEXT,
  decided_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE audit_logs (
  id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  actor_id     UUID REFERENCES users(id),
  action       VARCHAR(60) NOT NULL,
  target_type  VARCHAR(40),
  target_id    UUID,
  metadata     JSONB,
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE notifications (
  id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  recipient_id  UUID        NOT NULL REFERENCES users(id),
  type          VARCHAR(40) NOT NULL,
  reference_id  UUID,
  message       VARCHAR(255) NOT NULL,
  read_at       TIMESTAMPTZ,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Identity schema (workflow code is part of the remaining 30%)
CREATE TABLE identity.student_mappings (
  id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  case_id       UUID NOT NULL REFERENCES public.cases(id),
  student_ref   VARCHAR(40) NOT NULL,
  identity_key  VARCHAR(120) NOT NULL,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE identity.identity_access_requests (
  id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  case_id       UUID NOT NULL REFERENCES public.cases(id),
  requester_id  UUID NOT NULL REFERENCES public.users(id),
  reason        TEXT NOT NULL,
  status        VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  approver_id   UUID REFERENCES public.users(id),
  decided_at    TIMESTAMPTZ,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_cases_student     ON cases(student_id);
CREATE INDEX idx_cases_created     ON cases(created_at);
CREATE INDEX idx_tasks_case        ON tasks(case_id);
CREATE INDEX idx_tasks_dept_status ON tasks(department_id, status);
CREATE INDEX idx_tasks_due         ON tasks(due_at);
CREATE INDEX idx_consent_task      ON consent_records(task_id, decided_at);
CREATE INDEX idx_audit_created     ON audit_logs(created_at);
CREATE INDEX idx_notif_recipient   ON notifications(recipient_id, read_at);
