import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import api, { errorMessage } from '../../api/client'
import { Empty, ErrorBox, PageHeader, Spinner, StatusBadge, fmtDate } from '../../components/ui'

export default function CaseQueue() {
  const [cases, setCases] = useState(null)
  const [error, setError] = useState('')
  const [filter, setFilter] = useState('ALL')
  useEffect(() => { api.get('/coordinator/cases').then((r) => setCases(r.data)).catch((e) => setError(errorMessage(e))) }, [])

  if (!cases) return <><ErrorBox message={error} /><Spinner /></>
  const shown = filter === 'ALL' ? cases : cases.filter((c) => c.status === filter)

  return (
    <>
      <PageHeader eyebrow="Care coordinator" title="Case queue"
        action={<select className="input w-44" value={filter} onChange={(e) => setFilter(e.target.value)}>
          {['ALL', 'OPEN', 'IN_PROGRESS', 'RESOLVED'].map((s) => <option key={s}>{s}</option>)}
        </select>} />
      {shown.length === 0 ? <Empty>No cases.</Empty> : (
        <div className="overflow-x-auto rounded-xl border bg-white">
          <table className="w-full text-sm">
            <thead className="bg-slate-50 text-left text-xs uppercase text-slate-500">
              <tr><th className="p-3">Case</th><th className="p-3">Category</th><th className="p-3">Tasks</th><th className="p-3">Submitted</th><th className="p-3">Status</th><th /></tr>
            </thead>
            <tbody className="divide-y">
              {shown.map((c) => (
                <tr key={c.id} className="hover:bg-slate-50">
                  <td className="p-3 font-semibold text-navy">{c.caseCode}</td>
                  <td className="p-3">{c.category}</td>
                  <td className="p-3">{c.taskCount}</td>
                  <td className="p-3">{fmtDate(c.createdAt)}</td>
                  <td className="p-3"><StatusBadge status={c.status} /></td>
                  <td className="p-3 text-right"><Link className="btn-ghost" to={`/coordinator/cases/${c.id}`}>Review</Link></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}
