import { useEffect, useState } from 'react'
import { AlertTriangle } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { Empty, ErrorBox, PageHeader, Spinner, StatusBadge, fmtDate } from '../../components/ui'

const STATUSES = ['AWAITING_CONSENT', 'OPEN', 'IN_PROGRESS', 'DONE', 'DECLINED', 'REVOKED']

export default function Overview() {
  const [d, setD] = useState(null)
  const [error, setError] = useState('')
  useEffect(() => { api.get('/supervisor/overview').then((r) => setD(r.data)).catch((e) => setError(errorMessage(e))) }, [])
  if (!d) return <><ErrorBox message={error} /><Spinner /></>

  return (
    <>
      <PageHeader eyebrow="Supervisor" title="Workload & SLA overview" />
      <div className="mb-6 grid grid-cols-2 gap-3 md:grid-cols-4">
        <Stat label="Total cases" value={d.totalCases} />
        <Stat label="Active tasks" value={(d.byStatus.OPEN || 0) + (d.byStatus.IN_PROGRESS || 0)} />
        <Stat label="Awaiting consent" value={d.byStatus.AWAITING_CONSENT || 0} />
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
            <div key={t.id} className="card flex items-center justify-between">
              <div><p className="font-semibold text-navy">{t.departmentName} · {t.taskType}</p>
                <p className="text-xs text-red-600">Due {fmtDate(t.dueAt)} · {t.daysOverdue} day(s) overdue</p></div>
              <StatusBadge status={t.status} />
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
