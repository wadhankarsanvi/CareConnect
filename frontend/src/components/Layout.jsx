import { useEffect, useRef, useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { Bell, HeartHandshake, LogOut } from 'lucide-react'
import { useAuth } from '../auth/AuthContext'
import api from '../api/client'
import { fmtDate } from './ui'

const NAV = {
  STUDENT: [['/student/dashboard', 'Dashboard'], ['/student/cases/new', 'New request']],
  COORDINATOR: [['/coordinator/cases', 'Case queue']],
  STAFF: [['/office/tasks', 'Department tasks']],
  SUPERVISOR: [['/supervisor/dashboard', 'Overview'], ['/audit', 'Audit log']],
  IDENTITY_OFFICER: [['/identity/requests', 'Identity requests']],
  ADMIN: [['/admin', 'Admin'], ['/audit', 'Audit log']],
}

const ROUTE_BY_TYPE = {
  CONSENT_REQUIRED: '/student/dashboard',
  TASK_ASSIGNED: '/office/tasks',
  TASK_REVOKED: '/office/tasks',
  TASK_ESCALATED: '/office/tasks',
  TASK_COMPLETED: '/student/dashboard',
  REQUEST_RECEIVED: '/student/dashboard',
  REQUEST_ANSWERED: '/office/tasks',
}

export default function Layout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [unread, setUnread] = useState(0)
  const [open, setOpen] = useState(false)
  const [items, setItems] = useState([])
  const [loadingList, setLoadingList] = useState(false)
  const menuRef = useRef(null)

  const fetchUnread = async () => {
    try {
      const { data } = await api.get('/notifications/unread-count')
      setUnread(data.count ?? 0)
    } catch { /* ignore transient polling errors */ }
  }

  const fetchList = async () => {
    setLoadingList(true)
    try {
      const { data } = await api.get('/notifications')
      setItems(data)
    } catch { /* ignore */ } finally {
      setLoadingList(false)
    }
  }

  useEffect(() => {
    fetchUnread()
    const id = setInterval(fetchUnread, 30000)
    return () => clearInterval(id)
  }, [])

  useEffect(() => {
    if (!open) return
    const onDown = (e) => {
      if (menuRef.current && !menuRef.current.contains(e.target)) setOpen(false)
    }
    document.addEventListener('mousedown', onDown)
    return () => document.removeEventListener('mousedown', onDown)
  }, [open])

  const toggleMenu = () => {
    const next = !open
    setOpen(next)
    if (next) fetchList()
  }

  const handleClickNotification = async (n) => {
    if (!n.readAt) {
      try {
        await api.post(`/notifications/${n.id}/read`)
        setItems((prev) => prev.map((x) => (x.id === n.id ? { ...x, readAt: new Date().toISOString() } : x)))
        setUnread((c) => Math.max(0, c - 1))
      } catch { /* ignore */ }
    }
    setOpen(false)
    const target = ROUTE_BY_TYPE[n.type]
    if (target) navigate(n.type === 'REQUEST_ANSWERED' && n.referenceId
      ? `/office/tasks/${n.referenceId}`
      : target)
  }

  const handleMarkAllRead = async () => {
    try {
      await api.post('/notifications/read-all')
      const now = new Date().toISOString()
      setItems((prev) => prev.map((x) => (x.readAt ? x : { ...x, readAt: now })))
      setUnread(0)
    } catch { /* ignore */ }
  }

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
            <div className="relative" ref={menuRef}>
              <button
                type="button"
                onClick={toggleMenu}
                className="relative rounded-md p-1.5 hover:bg-white/10"
                title="Notifications"
                aria-label="Notifications"
              >
                <Bell size={18} />
                {unread > 0 && (
                  <span className="absolute -right-1 -top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-brand px-1 text-[10px] font-bold text-navy">
                    {unread > 99 ? '99+' : unread}
                  </span>
                )}
              </button>
              {open && (
                <div className="absolute right-0 z-50 mt-2 w-80 overflow-hidden rounded-xl border border-slate-200 bg-white text-slate-900 shadow-lg">
                  <div className="flex items-center justify-between border-b border-slate-100 px-3 py-2">
                    <span className="text-xs font-bold uppercase tracking-wider text-slate-500">Notifications</span>
                    {unread > 0 && (
                      <button
                        type="button"
                        onClick={handleMarkAllRead}
                        className="text-xs font-medium text-sky-700 hover:underline"
                      >
                        Mark all read
                      </button>
                    )}
                  </div>
                  <div className="max-h-80 divide-y divide-slate-100 overflow-y-auto">
                    {loadingList ? (
                      <div className="px-3 py-6 text-center text-xs text-slate-400">Loading…</div>
                    ) : items.length === 0 ? (
                      <div className="px-3 py-6 text-center text-xs text-slate-500">No notifications yet.</div>
                    ) : (
                      items.map((n) => (
                        <button
                          key={n.id}
                          type="button"
                          onClick={() => handleClickNotification(n)}
                          className={`block w-full px-3 py-2.5 text-left hover:bg-slate-50 ${!n.readAt ? 'bg-sky-50/60' : ''}`}
                        >
                          <div className="flex items-start justify-between gap-2">
                            <p className={`text-xs ${!n.readAt ? 'font-semibold text-slate-900' : 'text-slate-700'}`}>
                              {n.message}
                            </p>
                            {!n.readAt && <span className="mt-1 h-2 w-2 shrink-0 rounded-full bg-sky-500" />}
                          </div>
                          <p className="mt-1 text-[11px] text-slate-400">{fmtDate(n.createdAt)}</p>
                        </button>
                      ))
                    )}
                  </div>
                </div>
              )}
            </div>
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
