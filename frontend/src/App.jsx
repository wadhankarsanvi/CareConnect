import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './auth/AuthContext'
import { HOME_BY_ROLE } from './constants'
import Layout from './components/Layout'
import { Spinner } from './components/ui'
import Login from './pages/Login'
import Placeholder from './pages/Placeholder'
import StudentDashboard from './pages/student/StudentDashboard'
import NewCase from './pages/student/NewCase'
import StudentCaseDetail from './pages/student/CaseDetail'
import CaseQueue from './pages/coordinator/CaseQueue'
import CaseSplit from './pages/coordinator/CaseSplit'
import TaskQueue from './pages/office/TaskQueue'
import TaskDetail from './pages/office/TaskDetail'
import Overview from './pages/supervisor/Overview'
import IdentityQueue from './pages/identity/IdentityQueue'
import IdentityDetail from './pages/identity/IdentityDetail'
import AuditLog from './pages/audit/AuditLog'
import AdminDashboard from './pages/admin/AdminDashboard'

// Route guards are UX only. The backend enforces every permission independently.
function RequireRole({ roles, children }) {
  const { user, loading } = useAuth()
  if (loading) return <Spinner />
  if (!user) return <Navigate to="/login" replace />
  if (roles && !roles.includes(user.role)) return <Navigate to={HOME_BY_ROLE[user.role]} replace />
  return children
}

export default function App() {
  const { user } = useAuth()
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route element={<RequireRole><Layout /></RequireRole>}>
        <Route path="/student/dashboard" element={<RequireRole roles={['STUDENT']}><StudentDashboard /></RequireRole>} />
        <Route path="/student/cases/new" element={<RequireRole roles={['STUDENT']}><NewCase /></RequireRole>} />
        <Route path="/student/cases/:caseId" element={<RequireRole roles={['STUDENT']}><StudentCaseDetail /></RequireRole>} />
        <Route path="/coordinator/cases" element={<RequireRole roles={['COORDINATOR']}><CaseQueue /></RequireRole>} />
        <Route path="/coordinator/cases/:caseId" element={<RequireRole roles={['COORDINATOR']}><CaseSplit /></RequireRole>} />
        <Route path="/office/tasks" element={<RequireRole roles={['STAFF']}><TaskQueue /></RequireRole>} />
        <Route path="/office/tasks/:taskId" element={<RequireRole roles={['STAFF']}><TaskDetail /></RequireRole>} />
        <Route path="/supervisor/dashboard" element={<RequireRole roles={['SUPERVISOR']}><Overview /></RequireRole>} />
        <Route path="/identity/requests" element={<RequireRole roles={['IDENTITY_OFFICER']}><IdentityQueue /></RequireRole>} />
        <Route path="/identity/requests/:requestId" element={<RequireRole roles={['IDENTITY_OFFICER', 'COORDINATOR']}><IdentityDetail /></RequireRole>} />
        <Route path="/audit" element={<RequireRole roles={['SUPERVISOR', 'ADMIN']}><AuditLog /></RequireRole>} />
        <Route path="/admin" element={<RequireRole roles={['ADMIN']}><AdminDashboard /></RequireRole>} />
      </Route>
      <Route path="*" element={<Navigate to={user ? HOME_BY_ROLE[user.role] : '/login'} replace />} />
    </Routes>
  )
}
