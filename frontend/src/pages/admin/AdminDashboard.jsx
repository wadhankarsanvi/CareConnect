import { useEffect, useState } from 'react'
import { UserPlus } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { Empty, ErrorBox, PageHeader, SkeletonList, Toast } from '../../components/ui'

export default function AdminDashboard() {
  const { user: me } = useAuth()
  const [users, setUsers] = useState(null)
  const [departments, setDepartments] = useState([])
  const [form, setForm] = useState({ fullName: '', email: '', departmentCode: '', password: '' })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [toast, setToast] = useState('')

  const load = () =>
    Promise.all([api.get('/admin/users'), api.get('/admin/departments')])
      .then(([u, d]) => {
        setUsers(u.data)
        setDepartments(d.data)
      })
      .catch((e) => setError(errorMessage(e)))

  useEffect(() => { load() }, [])

  const showToast = (msg) => {
    setToast(msg)
    setTimeout(() => setToast(''), 3500)
  }

  const createStaff = async (e) => {
    e.preventDefault()
    setBusy(true); setError('')
    try {
      const payload = {
        fullName: form.fullName,
        email: form.email,
        departmentCode: form.departmentCode,
        ...(form.password.trim() ? { password: form.password.trim() } : {}),
      }
      await api.post('/admin/users', payload)
      setForm({ fullName: '', email: '', departmentCode: '', password: '' })
      showToast('Demo staff user created.')
      await load()
    } catch (err) { setError(errorMessage(err)) } finally { setBusy(false) }
  }

  const toggleActive = async (u) => {
    setError('')
    try {
      await api.patch(`/admin/users/${u.id}/active`, { active: !u.active })
      showToast(`${u.email} ${u.active ? 'deactivated' : 'activated'}.`)
      await load()
    } catch (err) { setError(errorMessage(err)) }
  }

  return (
    <>
      <PageHeader eyebrow="Administration" title="Users & departments" />
      <Toast message={toast} onClose={() => setToast('')} />
      <ErrorBox message={error} />

      <div className="mb-6 grid gap-6 lg:grid-cols-3">
        <form onSubmit={createStaff} className="card space-y-3 lg:col-span-2">
          <div className="flex items-center gap-2 font-semibold text-navy">
            <UserPlus size={18} /> Create demo staff user
          </div>
          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="label">Full name</label>
              <input className="input" required value={form.fullName}
                onChange={(e) => setForm({ ...form, fullName: e.target.value })} placeholder="Wendy Wellbeing" />
            </div>
            <div>
              <label className="label">Email</label>
              <input className="input" type="email" required value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })} placeholder="wellbeing@uni.edu" />
            </div>
            <div>
              <label className="label">Department</label>
              <select className="input" required value={form.departmentCode}
                onChange={(e) => setForm({ ...form, departmentCode: e.target.value })}>
                <option value="">Select…</option>
                {departments.map((d) => <option key={d.code} value={d.code}>{d.name}</option>)}
              </select>
            </div>
            <div>
              <label className="label">Password (optional)</label>
              <input className="input" type="password" minLength={8} value={form.password}
                onChange={(e) => setForm({ ...form, password: e.target.value })} placeholder="Defaults to Password123!" />
            </div>
          </div>
          <button type="submit" className="btn-primary" disabled={busy}>
            {busy ? 'Creating…' : 'Create staff user'}
          </button>
        </form>

        <div className="card space-y-2">
          <p className="text-xs font-semibold uppercase text-slate-500">Active departments</p>
          {departments.length === 0 ? <p className="text-sm text-slate-500">Loading…</p> : (
            <ul className="space-y-1.5 text-sm">
              {departments.map((d) => (
                <li key={d.id} className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-1.5">
                  <span className="font-medium text-navy">{d.name}</span>
                  <span className="font-mono text-xs text-slate-500">{d.code}</span>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>

      <h2 className="mb-3 font-semibold text-navy">Users</h2>
      {!users ? <SkeletonList rows={4} /> : users.length === 0 ? <Empty>No users found.</Empty> : (
        <div className="card overflow-hidden p-0">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-2.5">Name</th>
                  <th className="px-4 py-2.5">Email</th>
                  <th className="px-4 py-2.5">Role</th>
                  <th className="px-4 py-2.5">Department</th>
                  <th className="px-4 py-2.5">Status</th>
                  <th className="px-4 py-2.5 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {users.map((u) => (
                  <tr key={u.id} className="hover:bg-slate-50/70">
                    <td className="whitespace-nowrap px-4 py-2.5 font-medium text-navy">{u.fullName}</td>
                    <td className="whitespace-nowrap px-4 py-2.5 text-xs text-slate-700">{u.email}</td>
                    <td className="whitespace-nowrap px-4 py-2.5 text-xs text-slate-600">{u.role}</td>
                    <td className="whitespace-nowrap px-4 py-2.5 text-xs text-slate-600">{u.departmentName || '—'}</td>
                    <td className="whitespace-nowrap px-4 py-2.5">
                      <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${u.active ? 'bg-green-100 text-green-800' : 'bg-slate-200 text-slate-700'}`}>
                        {u.active ? 'ACTIVE' : 'INACTIVE'}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-4 py-2.5 text-right">
                      <button
                        type="button"
                        className={u.active ? 'btn-danger py-1 text-xs' : 'btn-green py-1 text-xs'}
                        disabled={u.id === me.id}
                        onClick={() => toggleActive(u)}
                      >
                        {u.active ? 'Deactivate' : 'Activate'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </>
  )
}
