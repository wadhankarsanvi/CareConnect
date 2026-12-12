-- Backfill supervisor@uni.edu department assignments for databases seeded before V4.
INSERT INTO public.supervisor_departments (supervisor_id, department_id)
SELECT u.id, d.id
FROM public.users u
JOIN public.departments d ON d.code IN ('FEES', 'ACADEMIC')
WHERE lower(u.email) = 'supervisor@uni.edu'
ON CONFLICT DO NOTHING;
