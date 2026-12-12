export const HOME_BY_ROLE = {
  STUDENT: '/student/dashboard',
  COORDINATOR: '/coordinator/cases',
  STAFF: '/office/tasks',
  SUPERVISOR: '/supervisor/dashboard',
  IDENTITY_OFFICER: '/identity/requests',
  ADMIN: '/admin',
}

export const CATEGORIES = [
  ['ACADEMIC_SUPPORT', 'Academic support'],
  ['FINANCIAL', 'Fees & finance'],
  ['ACCOMMODATION', 'Accommodation'],
  ['WELLBEING', 'Wellbeing'],
  ['DISABILITY', 'Disability support'],
  ['OTHER', 'Other'],
]

// Must match TaskService.ALLOWED_FIELDS on the backend. `auto` = filled from the case.
export const SHAREABLE_FIELDS = [
  { key: 'caseCode', label: 'Case code (pseudonymous)', auto: true },
  { key: 'category', label: 'Case category', auto: true },
  { key: 'issueSummary', label: 'Issue summary', auto: true, editable: true },
  { key: 'preferredContact', label: 'Preferred contact method', auto: true },
  { key: 'semester', label: 'Semester' },
  { key: 'feeTerm', label: 'Fee term' },
  { key: 'courseCode', label: 'Course code' },
  { key: 'accommodationBlock', label: 'Accommodation block' },
]

export const FIELD_LABEL = Object.fromEntries(SHAREABLE_FIELDS.map((f) => [f.key, f.label]))

export const DEMO_ACCOUNTS = [
  ['student@uni.edu', 'Student'],
  ['coordinator@uni.edu', 'Coordinator'],
  ['fees@uni.edu', 'Fees staff'],
  ['academic@uni.edu', 'Academic staff'],
  ['supervisor@uni.edu', 'Supervisor'],
]
export const DEMO_PASSWORD = 'Password123!'
