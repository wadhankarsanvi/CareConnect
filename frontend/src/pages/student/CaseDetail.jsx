import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import api, { errorMessage } from '../../api/client'
import { ErrorBox, PageHeader, Spinner, StatusBadge, fmtDate, Empty } from '../../components/ui'

export default function StudentCaseDetail() {
  const { caseId } = useParams()
  const [data, setData] = useState(null)
  const [error, setError] = useState('')

  const load = () => api.get(`/student/cases/${caseId}`).then((r) => setData(r.data)).catch((e) => setError(errorMessage(e)))
  useEffect(() => { load() }, [caseId])

  const withdraw = async (taskId) => {
    if (!window.confirm('Withdraw consent? The department will lose access to this information immediately.')) return
    try { await api.post(`/student/tasks/${taskId}/withdraw`); await load() } catch (e) { setError(errorMessage(e)) }
  }

  if (!data) return <><ErrorBox message={error} />{!error && <Spinner />}</>

  return (
    <>
      <PageHeader eyebrow={`Case ${data.caseCode}`} title="Request details" action={<StatusBadge status={data.status} />} />
      <ErrorBox message={error} />
      <div className="card mb-6">
        <p className="text-xs text-slate-500">Submitted {fmtDate(data.createdAt)}</p>
        <p className="mt-2 whitespace-pre-wrap text-slate-800">{data.summary}</p>
      </div>
      <h2 className="mb-3 font-semibold text-navy">Departments involved</h2>
      {data.tasks.length === 0 ? <Empty>A coordinator will review your request soon.</Empty> : (
        <div className="space-y-3">
          {data.tasks.map((t) => (
            <div key={t.id} className="card flex flex-wrap items-center justify-between gap-3">
              <div>
                <p className="font-semibold text-navy">{t.departmentName}</p>
                <p className="text-sm text-slate-600">{t.purpose}</p>
                <p className="text-xs text-slate-500">Due {fmtDate(t.dueAt)}</p>
              </div>
              <div className="flex items-center gap-3">
                <StatusBadge status={t.status} />
                {['OPEN', 'IN_PROGRESS', 'DONE'].includes(t.status) && (
                  <button className="btn-danger" onClick={() => withdraw(t.id)}>Withdraw consent</button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}
    </>
  )
}
