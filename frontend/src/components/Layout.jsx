import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { HeartHandshake, LogOut } from 'lucide-react'
import { useAuth } from '../auth/AuthContext'

const NAV = {
  STUDENT: [['/student/dashboard', 'Dashboard'], ['/student/cases/new', 'New request']],
  COORDINATOR: [['/coordinator/cases', 'Case queue']],
  STAFF: [['/office/tasks', 'Department tasks']],
  SUPERVISOR: [['/supervisor/dashboard', 'Overview'], ['/audit', 'Audit log']],
  IDENTITY_OFFICER: [['/identity/requests', 'Identity requests']],
  ADMIN: [['/audit', 'Audit log']],
}

export default function Layout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  return (
    <div className="min-h-screen">
      <header className="bg-navy text-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-6 px-4 py-3">
          <div className="flex items-center gap-2 font-bold">
            <HeartHandshake className="text-brand" /> CareConnect
          </div>
          <nav className="flex flex-1 gap-1">
            {(NAV[user.role] || []).map(([to, label]) => (
              <NavLink key={to} to={to} end
                className={({ isActive }) => `rounded-md px-3 py-1.5 text-sm ${isActive ? 'bg-white/15 text-brand' : 'text-slate-200 hover:bg-white/10'}`}>
                {label}
              </NavLink>
            ))}
          </nav>
          <div className="flex items-center gap-3 text-sm">
            <span className="text-slate-300">
              {user.fullName} · {user.role.replace('_', ' ').toLowerCase()}{user.departmentName ? ` · ${user.departmentName}` : ''}
            </span>
            <button onClick={() => { logout(); navigate('/login') }} className="rounded-md p-1.5 hover:bg-white/10" title="Sign out">
              <LogOut size={18} />
            </button>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-6xl px-4 py-8"><Outlet /></main>
    </div>
  )
}
