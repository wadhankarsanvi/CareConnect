import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Lock, Plus, ShieldCheck } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { CATEGORIES, FIELD_LABEL } from '../../constants'
import { Empty, ErrorBox, FieldTable, PageHeader, SkeletonList, StatusBadge, Toast, fmtDate } from '../../components/ui'
import StudentTaskRequests from './StudentTaskRequests'

const CAT = Object.fromEntries(CATEGORIES)

export default function StudentDashboard() {
  const [cases, setCases] = useState(null)
  const [pending, setPending] = useState([])
  const [requests, setRequests] = useState([])
  const [error, setError] = useState('')
  const [toast, setToast] = useState('')
  const [busyId, setBusyId] = useState(null)

  const load = () =>
    Promise.all([
      api.get('/student/cases'),
      api.get('/student/tasks/pending-consent'),
      api.get('/student/requests'),
    ])
      .then(([c, p, r]) => { setCases(c.data); setPending(p.data); setRequests(r.data) })
      .catch((e) => setError(errorMessage(e)))

  useEffect(() => { load() }, [])

  const decide = async (task, decision) => {
    setBusyId(task.taskId); setError('')
    try {
      await api.post(`/student/tasks/${task.taskId}/consent`, { decision, snapshotVersion: task.snapshotVersion })
      setToast(decision === 'APPROVE' ? 'Sharing approved for this department.' : 'Sharing declined.')
      setTimeout(() => setToast(''), 3500)
      await load()
    } catch (e) {
      if (e?.response?.status === 409) {
        setError('The sharing details changed, reloading…')
        await load()
      } else {
        setError(errorMessage(e))
      }
    } finally { setBusyId(null) }
  }

  if (!cases) return <><ErrorBox message={error} /><SkeletonList rows={3} /></>

  return (
    <>
      <PageHeader eyebrow="Student" title="My support"
        action={<Link to="/student/cases/new" className="btn-green"><Plus size={16} /> New request</Link>} />
      <Toast message={toast} onClose={() => setToast('')} />
      <ErrorBox message={error} />

      <div className="mb-6 rounded-xl border border-sky-200 bg-sky-50/70 p-4 text-sm text-slate-700">
        <p className="mb-1 flex items-center gap-2 font-semibold text-navy">
          <Lock size={15} className="text-sky-700" /> How your data is shared
        </p>
        <p className="text-xs leading-relaxed text-slate-600">
          You submit one request. A care coordinator proposes only the minimum fields each department needs, and
          nothing is shared until you explicitly approve that department&apos;s card below. You can withdraw consent at any time.
        </p>
      </div>

      {pending.length > 0 && (
        <section className="mb-8">
          <h2 className="mb-3 flex items-center gap-2 font-semibold text-navy">
            <ShieldCheck size={18} className="text-violet-600" /> Sharing decisions needed ({pending.length})
          </h2>
          <div className="grid gap-4 md:grid-cols-2">
            {pending.map((t) => (
              <div key={t.taskId} className="card border-l-4 border-l-violet-500">
                <p className="text-xs text-slate-500">{t.caseCode} · version {t.snapshotVersion}</p>
                <h3 className="font-semibold text-navy">{t.departmentName}</h3>
                <p className="mb-3 text-sm text-slate-600"><span className="font-medium">Purpose:</span> {t.purpose}</p>
                <p className="mb-1 text-xs font-semibold uppercase text-slate-500">Exactly what will be shared</p>
                <FieldTable fields={t.fields} labels={FIELD_LABEL} />
                <div className="mt-4 flex gap-2">
                  <button className="btn-green" disabled={busyId === t.taskId} onClick={() => decide(t, 'APPROVE')}>Approve</button>
                  <button className="btn-ghost" disabled={busyId === t.taskId} onClick={() => decide(t, 'DECLINE')}>Decline</button>
                </div>
              </div>
            ))}
          </div>
        </section>
      )}

      <StudentTaskRequests requests={requests} onChanged={load} />

      <h2 className="mb-3 font-semibold text-navy">My requests</h2>
      {cases.length === 0 ? (
        <Empty>No requests yet. Start one and a coordinator will join up the right departments.</Empty>
      ) : (
        <div className="space-y-3">
          {cases.map((c) => (
            <Link key={c.id} to={`/student/cases/${c.id}`} className="card flex items-center justify-between hover:border-navy/40">
              <div>
                <p className="font-semibold text-navy">{c.caseCode} · {CAT[c.category] || c.category}</p>
                <p className="text-xs text-slate-500">{fmtDate(c.createdAt)} · {c.taskCount} department task(s)</p>
              </div>
              <StatusBadge status={c.status} />
            </Link>
          ))}
        </div>
      )}
    </>
  )
}
