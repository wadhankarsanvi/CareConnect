import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { Lock } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { FIELD_LABEL } from '../../constants'
import { ErrorBox, FieldTable, PageHeader, Spinner, StatusBadge, fmtDate } from '../../components/ui'

const NEXT = { OPEN: ['IN_PROGRESS', 'DONE'], IN_PROGRESS: ['OPEN', 'DONE'], DONE: [] }

export default function TaskDetail() {
  const { taskId } = useParams()
  const [t, setTask] = useState(null)
  const [note, setNote] = useState('')
  const [error, setError] = useState('')
  const [notFound, setNotFound] = useState(false)

  useEffect(() => {
    api.get(`/office/tasks/${taskId}`)
      .then((r) => { setTask(r.data); setNote(r.data.adminNote || '') })
      .catch((e) => (e.response?.status === 404 ? setNotFound(true) : setError(errorMessage(e))))
  }, [taskId])

  const move = async (status) => {
    setError('')
    try { const r = await api.patch(`/office/tasks/${taskId}/status`, { status, note }); setTask(r.data) }
    catch (e) { e.response?.status === 404 ? setNotFound(true) : setError(errorMessage(e)) }
  }

  if (notFound) return (
    <div className="card flex flex-col items-center gap-3 py-12 text-center">
      <Lock className="text-slate-400" size={36} />
      <p className="font-semibold text-navy">Task not available</p>
      <p className="max-w-md text-sm text-slate-500">It may belong to another department, or the student has not approved (or has withdrawn) sharing.</p>
      <Link to="/office/tasks" className="btn-ghost">Back to queue</Link>
    </div>
  )
  if (!t) return <><ErrorBox message={error} /><Spinner /></>

  return (
    <>
      <PageHeader eyebrow={`Task · consent v${t.approvedVersion}`} title={t.taskType} action={<StatusBadge status={t.status} />} />
      <ErrorBox message={error} />
      <div className="grid gap-6 md:grid-cols-2">
        <div className="card space-y-3">
          <p className="text-sm"><span className="font-medium">Purpose:</span> {t.purpose}</p>
          <p className="text-xs text-slate-500">Due {fmtDate(t.dueAt)}</p>
          <p className="text-xs font-semibold uppercase text-slate-500">Information the student approved for you</p>
          <FieldTable fields={t.approvedFields} labels={FIELD_LABEL} />
        </div>
        <div className="card space-y-3">
          <label className="label">Administrative progress note</label>
          <textarea className="input min-h-28" value={note} onChange={(e) => setNote(e.target.value)} maxLength={1000}
            placeholder="Administrative notes only. Never record counselling content here." />
          <div className="flex flex-wrap gap-2">
            {NEXT[t.status].map((s) => (
              <button key={s} className={s === 'DONE' ? 'btn-green' : 'btn-ghost'} onClick={() => move(s)}>Mark {s.replace('_', ' ').toLowerCase()}</button>
            ))}
            {t.status !== 'DONE' && <button className="btn-ghost" onClick={() => move(t.status)}>Save note</button>}
          </div>
        </div>
      </div>
    </>
  )
}
