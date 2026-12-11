import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Plus, ShieldCheck } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { CATEGORIES, FIELD_LABEL } from '../../constants'
import { Empty, ErrorBox, FieldTable, PageHeader, Spinner, StatusBadge, fmtDate } from '../../components/ui'

const CAT = Object.fromEntries(CATEGORIES)

export default function StudentDashboard() {
  const [cases, setCases] = useState(null)
  const [pending, setPending] = useState([])
  const [error, setError] = useState('')
  const [busyId, setBusyId] = useState(null)

  const load = () =>
    Promise.all([api.get('/student/cases'), api.get('/student/tasks/pending-consent')])
      .then(([c, p]) => { setCases(c.data); setPending(p.data) })
      .catch((e) => setError(errorMessage(e)))

  useEffect(() => { load() }, [])

  const decide = async (task, decision) => {
    setBusyId(task.taskId); setError('')
    try {
      await api.post(`/student/tasks/${task.taskId}/consent`, { decision, snapshotVersion: task.snapshotVersion })
      await load()
    } catch (e) { setError(errorMessage(e)) } finally { setBusyId(null) }
  }

  if (!cases) return <><ErrorBox message={error} /><Spinner /></>

  return (
    <>
      <PageHeader eyebrow="Student" title="My support"
        action={<Link to="/student/cases/new" className="btn-green"><Plus size={16} /> New request</Link>} />
      <ErrorBox message={error} />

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
