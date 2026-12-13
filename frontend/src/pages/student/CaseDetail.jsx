import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import { Clock } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { ConfirmModal, Empty, ErrorBox, PageHeader, SkeletonList, StatusBadge, Toast, fmtDate } from '../../components/ui'
import StudentTaskRequests from './StudentTaskRequests'

const TIMELINE_LABEL = {
  CASE_CREATED: 'Case submitted',
  TASK_CREATED: 'Department task proposed',
  TASK_FIELDS_CHANGED: 'Shared fields updated (re-consent required)',
  CONSENT_APPROVE: 'Sharing approved',
  CONSENT_DECLINE: 'Sharing declined',
  CONSENT_WITHDRAWN: 'Consent withdrawn',
  TASK_STATUS_CHANGED: 'Task status updated',
  TASK_ESCALATED: 'Task escalated by supervisor',
}

export default function StudentCaseDetail() {
  const { caseId } = useParams()
  const [data, setData] = useState(null)
  const [timeline, setTimeline] = useState([])
  const [requests, setRequests] = useState([])
  const [error, setError] = useState('')
  const [toast, setToast] = useState('')
  const [confirmTaskId, setConfirmTaskId] = useState(null)
  const [busy, setBusy] = useState(false)

  const load = () =>
    Promise.all([
      api.get(`/student/cases/${caseId}`),
      api.get(`/student/cases/${caseId}/timeline`).catch(() => ({ data: [] })),
    ])
      .then(async ([c, t]) => {
        const threads = await Promise.all(c.data.tasks.map((task) =>
          api.get(`/student/tasks/${task.id}/requests`).then((r) => r.data)))
        setData(c.data)
        setTimeline(t.data || [])
        setRequests(threads.flat())
      })
      .catch((e) => setError(errorMessage(e)))

  useEffect(() => { load() }, [caseId])

  const confirmWithdraw = async () => {
    if (!confirmTaskId) return
    setBusy(true); setError('')
    try {
      await api.post(`/student/tasks/${confirmTaskId}/withdraw`)
      setConfirmTaskId(null)
      setToast('Consent withdrawn. Department access has been revoked.')
      setTimeout(() => setToast(''), 3500)
      await load()
    } catch (e) { setError(errorMessage(e)) } finally { setBusy(false) }
  }

  if (!data) return <><ErrorBox message={error} />{!error && <SkeletonList rows={3} />}</>

  return (
    <>
      <PageHeader eyebrow={`Case ${data.caseCode}`} title="Request details" action={<StatusBadge status={data.status} />} />
      <Toast message={toast} onClose={() => setToast('')} />
      <ErrorBox message={error} />
      <StudentTaskRequests requests={requests} onChanged={load} />
      <ConfirmModal
        open={Boolean(confirmTaskId)}
        title="Withdraw consent?"
        message="The department will lose access to this information immediately."
        confirmLabel="Withdraw consent"
        danger
        busy={busy}
        onConfirm={confirmWithdraw}
        onCancel={() => setConfirmTaskId(null)}
      />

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
                {t.consentActive && ['OPEN', 'IN_PROGRESS', 'WAITING_ON_STUDENT', 'DONE'].includes(t.status) && (
                  <button className="btn-danger" onClick={() => setConfirmTaskId(t.id)}>Withdraw consent</button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      <h2 className="mb-3 mt-8 flex items-center gap-2 font-semibold text-navy">
        <Clock size={17} /> Case timeline
      </h2>
      {timeline.length === 0 ? <Empty>No timeline events recorded yet.</Empty> : (
        <ol className="card space-y-3 border-l-2 border-l-slate-200">
          {timeline.map((ev) => (
            <li key={ev.id} className="flex flex-wrap items-baseline justify-between gap-2 border-b border-slate-100 pb-2 text-sm last:border-0 last:pb-0">
              <div>
                <span className="font-medium text-navy">{TIMELINE_LABEL[ev.action] || ev.action}</span>
                {ev.departmentName && <span className="ml-2 text-xs text-slate-500">· {ev.departmentName}</span>}
              </div>
              <span className="text-xs text-slate-400">{fmtDate(ev.createdAt)}</span>
            </li>
          ))}
        </ol>
      )}
    </>
  )
}
