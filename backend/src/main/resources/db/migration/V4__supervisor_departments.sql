-- Supervisor department scoping
CREATE TABLE public.supervisor_departments (
  supervisor_id  UUID NOT NULL REFERENCES public.users(id),
  department_id  UUID NOT NULL REFERENCES public.departments(id),
  PRIMARY KEY (supervisor_id, department_id)
);

GRANT SELECT, INSERT, DELETE ON public.supervisor_departments TO careconnect_app;
