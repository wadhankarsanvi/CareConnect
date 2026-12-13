import { useEffect, useState } from 'react'
import { AlertTriangle, BellRing, Sparkles } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { Empty, ErrorBox, PageHeader, SkeletonList, StatusBadge, Toast, fmtDate } from '../../components/ui'

const STATUSES = ['AWAITING_CONSENT', 'OPEN', 'IN_PROGRESS', 'WAITING_ON_STUDENT', 'DONE', 'DECLINED', 'REVOKED']

export default function Overview() {
  const [d, setD] = useState(null)
  const [error, setError] = useState('')
  const [toast, setToast] = useState('')
  const [escalatingId, setEscalatingId] = useState(null)
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)
  const [aiReport, setAiReport] = useState('')
  const [aiBusy, setAiBusy] = useState(false)

  const load = () =>
    api.get('/supervisor/overview').then((r) => setD(r.data)).catch((e) => setError(errorMessage(e)))

  useEffect(() => { load() }, [])

  const escalate = async (taskId) => {
    setBusy(true); setError('')
    try {
      await api.post(`/supervisor/tasks/${taskId}/escalate`, { note })
      setEscalatingId(null); setNote('')
      setToast('Department staff notified of escalation.')
      setTimeout(() => setToast(''), 3500)
    } catch (e) { setError(errorMessage(e)) } finally { setBusy(false) }
  }

  const generateReport = async () => {
    setAiBusy(true); setError('')
    try {
      const { data } = await api.post('/supervisor/ai/report')
      setAiReport(data.report || '')
    } catch (e) { setError(errorMessage(e)) } finally { setAiBusy(false) }
  }

  if (!d) return <><ErrorBox message={error} /><SkeletonList rows={4} /></>

  return (
    <>
      <PageHeader
        eyebrow="Supervisor"
        title="Workload & SLA overview"
        action={
          <button type="button" className="btn-ghost" disabled={aiBusy} onClick={generateReport}>
            <Sparkles size={16} /> {aiBusy ? 'Generating…' : 'AI report'}
          </button>
        }
      />
      <Toast message={toast} onClose={() => setToast('')} />
      <ErrorBox message={error} />
      {aiReport && (
        <div className="card mb-6 border-l-4 border-l-violet-500 bg-violet-50/40">
          <p className="mb-1 text-xs font-semibold uppercase text-violet-900">AI status report</p>
          <p className="whitespace-pre-wrap text-sm leading-relaxed text-slate-800">{aiReport}</p>
        </div>
      )}
      <div className="mb-6 grid grid-cols-2 gap-3 md:grid-cols-4">
        <Stat label="Total cases" value={d.totalCases} />
        <Stat label="Active tasks" value={(d.byStatus.OPEN || 0) + (d.byStatus.IN_PROGRESS || 0)} />
        <Stat label="Awaiting consent" value={d.byStatus.AWAITING_CONSENT || 0} />
        <Stat label="Waiting on student" value={d.waitingOnStudent || 0} />
        <Stat label="Overdue" value={d.overdue.length} danger />
      </div>

      <h2 className="mb-3 font-semibold text-navy">Tasks by department</h2>
      <div className="mb-8 overflow-x-auto rounded-xl border bg-white">
        <table className="w-full text-sm">
          <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500">
            <tr><th className="p-3">Department</th>{STATUSES.map((s) => <th key={s} className="p-3">{s.replace('_', ' ')}</th>)}</tr>
          </thead>
          <tbody className="divide-y">
            {Object.entries(d.byDepartment).map(([dept, counts]) => (
              <tr key={dept}><td className="p-3 font-medium">{dept}</td>{STATUSES.map((s) => <td key={s} className="p-3">{counts[s] || 0}</td>)}</tr>
            ))}
          </tbody>
        </table>
      </div>

      <h2 className="mb-3 flex items-center gap-2 font-semibold text-navy"><AlertTriangle size={18} className="text-red-500" /> Overdue tasks</h2>
      {d.overdue.length === 0 ? <Empty>Nothing overdue.</Empty> : (
        <div className="space-y-2">
          {d.overdue.map((t) => (
            <div key={t.id} className="card space-y-2">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <p className="font-semibold text-navy">{t.departmentName} · {t.taskType}</p>
                  <p className="text-xs text-red-600">Due {fmtDate(t.dueAt)} · {t.daysOverdue} day(s) overdue</p>
                </div>
                <div className="flex items-center gap-2">
                  <StatusBadge status={t.status} />
                  <button
                    type="button"
                    className="btn-ghost py-1 text-xs"
                    onClick={() => { setEscalatingId(escalatingId === t.id ? null : t.id); setNote('') }}
                  >
                    <BellRing size={14} /> Escalate
                  </button>
                </div>
              </div>
              {escalatingId === t.id && (
                <div className="flex flex-wrap gap-2 border-t pt-2">
                  <input
                    className="input flex-1"
                    placeholder="Optional escalation note…"
                    value={note}
                    onChange={(e) => setNote(e.target.value)}
                  />
                  <button type="button" className="btn-primary text-xs" disabled={busy} onClick={() => escalate(t.id)}>
                    {busy ? 'Sending…' : 'Send escalation'}
                  </button>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </>
  )
}

const Stat = ({ label, value, danger }) => (
  <div className={`card border-l-4 ${danger ? 'border-l-red-500' : 'border-l-brand'}`}>
    <p className="text-3xl font-bold text-navy">{value}</p><p className="text-sm text-slate-500">{label}</p>
  </div>
)
