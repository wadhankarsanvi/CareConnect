import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { Lock } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { FIELD_LABEL, SHAREABLE_FIELDS } from '../../constants'
import { ErrorBox, FieldTable, PageHeader, Spinner, StatusBadge, Toast, fmtDate } from '../../components/ui'

const NEXT = {
  OPEN: ['IN_PROGRESS', 'WAITING_ON_STUDENT', 'DONE'],
  IN_PROGRESS: ['OPEN', 'WAITING_ON_STUDENT', 'DONE'],
  WAITING_ON_STUDENT: ['IN_PROGRESS', 'DONE'],
  DONE: [],
}
const OUTCOMES = ['APPROVED', 'DECLINED', 'EXTENDED', 'NO_ACTION']
const AUTO_FIELDS = new Set(['caseCode', 'category', 'issueSummary', 'preferredContact'])

export default function TaskDetail() {
  const { taskId } = useParams()
  const navigate = useNavigate()
  const [t, setTask] = useState(null)
  const [thread, setThread] = useState([])
  const [note, setNote] = useState('')
  const [type, setType] = useState('INFO_REQUEST')
  const [body, setBody] = useState('')
  const [officeLocation, setOfficeLocation] = useState('')
  const [slots, setSlots] = useState([''])
  const [requestedFields, setRequestedFields] = useState([])
  const [fieldValues, setFieldValues] = useState({})
  const [outcome, setOutcome] = useState('APPROVED')
  const [reasonTemplate, setReasonTemplate] = useState('TASK_COMPLETED')
  const [outcomeNote, setOutcomeNote] = useState('')
  const [error, setError] = useState('')
  const [toast, setToast] = useState('')
  const [notFound, setNotFound] = useState(false)
  const [pausedForConsent, setPausedForConsent] = useState(false)
  const [busy, setBusy] = useState(false)

  const load = async () => {
    try {
      const { data } = await api.get(`/office/tasks/${taskId}`)
      setTask(data)
      setNote(data.adminNote || '')
      const requests = await api.get(`/office/tasks/${taskId}/requests`)
      setThread(requests.data)
    } catch (e) {
      if (e.response?.status === 404) setNotFound(true)
      else setError(errorMessage(e))
    }
  }

  useEffect(() => { load() }, [taskId])

  const move = async (status) => {
    setBusy(true); setError('')
    try {
      const r = await api.patch(`/office/tasks/${taskId}/status`, { status, note })
      setTask(r.data)
      const requests = await api.get(`/office/tasks/${taskId}/requests`)
      setThread(requests.data)
    } catch (e) {
      e.response?.status === 404 ? setNotFound(true) : setError(errorMessage(e))
    } finally { setBusy(false) }
  }

  const createRequest = async (e) => {
    e.preventDefault()
    setBusy(true); setError('')
    try {
      const proposedSlots = type === 'VISIT_INVITE'
        ? slots.filter(Boolean).map((slot) => new Date(slot).toISOString())
        : []
      const payload = { type, body, officeLocation: officeLocation || null, proposedSlots }
      if (type === 'FIELD_REQUEST') {
        payload.requestedFields = requestedFields
        payload.fieldValues = fieldValues
      }
      await api.post(`/office/tasks/${taskId}/requests`, payload)
      if (type === 'FIELD_REQUEST') {
        setPausedForConsent(true)
        setTask(null)
      } else {
        setBody('')
        setOfficeLocation('')
        setSlots([''])
        await load()
      }
      setToast(type === 'FIELD_REQUEST' ? 'Request sent. Fresh student consent is required.' : 'Request sent to the student.')
      setTimeout(() => setToast(''), 3500)
    } catch (e) {
      setError(errorMessage(e))
    } finally { setBusy(false) }
  }

  const setOutcomeRequest = async (e) => {
    e.preventDefault()
    setBusy(true); setError('')
    try {
      await api.post(`/office/tasks/${taskId}/outcome`, { outcome, reasonTemplate, note: outcomeNote || null })
      setOutcomeNote('')
      setToast('Outcome sent to the student.')
      setTimeout(() => setToast(''), 3500)
      await load()
    } catch (e) {
      e.response?.status === 404 ? setNotFound(true) : setError(errorMessage(e))
    } finally { setBusy(false) }
  }

  if (pausedForConsent) return (
    <div className="card space-y-3">
      <p className="font-semibold text-navy">Waiting for fresh student consent</p>
      <p className="text-sm text-slate-600">Your access to this task and its fields is paused until the student reviews the updated sharing request.</p>
      <Link to="/office/tasks" className="btn-ghost">Back to queue</Link>
    </div>
  )

  if (notFound) return (
    <div className="card flex flex-col items-center gap-3 py-12 text-center">
      <Lock className="text-slate-400" size={36} />
      <p className="font-semibold text-navy">Task not available</p>
      <p className="max-w-md text-sm text-slate-500">It may belong to another department, or the student has not approved (or has withdrawn) sharing.</p>
      <Link to="/office/tasks" className="btn-ghost">Back to queue</Link>
    </div>
  )
  if (!t) return <><ErrorBox message={error} /><Spinner /></>

  const newFieldsNeedingValues = requestedFields.filter((field) =>
    !AUTO_FIELDS.has(field) && !Object.prototype.hasOwnProperty.call(t.approvedFields || {}, field))

  return (
    <>
      <PageHeader eyebrow={`Task · consent v${t.approvedVersion}`} title={t.taskType} action={<StatusBadge status={t.status} />} />
      <Toast message={toast} onClose={() => setToast('')} />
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
              <button key={s} className={s === 'DONE' ? 'btn-green' : 'btn-ghost'} disabled={busy} onClick={() => move(s)}>
                Mark {s.replaceAll('_', ' ').toLowerCase()}
              </button>
            ))}
            {t.status !== 'DONE' && <button className="btn-ghost" disabled={busy} onClick={() => move(t.status)}>Save note</button>}
          </div>
        </div>
      </div>

      <section className="card mt-6 space-y-4">
        <div>
          <h2 className="font-semibold text-navy">Respond to student</h2>
          <p className="mt-1 text-xs text-slate-500">Use structured requests only. Keep personal contact details out of messages.</p>
        </div>
        <form className="space-y-3" onSubmit={createRequest}>
          <div>
            <label className="label">Request type</label>
            <select className="input" value={type} onChange={(e) => setType(e.target.value)}>
              <option value="INFO_REQUEST">Information request</option>
              <option value="VISIT_INVITE">Visit invitation</option>
              <option value="FIELD_REQUEST">Request additional shareable fields</option>
            </select>
          </div>
          <div>
            <label className="label">Message</label>
            <textarea required className="input min-h-24" value={body} maxLength={500}
              onChange={(e) => setBody(e.target.value)} placeholder="Briefly explain what is needed." />
            <p className="text-right text-xs text-slate-500">{body.length}/500</p>
          </div>
          {type === 'VISIT_INVITE' && (
            <>
              <div>
                <label className="label">Office location</label>
                <input className="input" maxLength={120} value={officeLocation} onChange={(e) => setOfficeLocation(e.target.value)} />
              </div>
              <div>
                <label className="label">Proposed appointment times (up to 3)</label>
                <div className="space-y-2">
                  {slots.map((slot, index) => (
                    <div key={index} className="flex gap-2">
                      <input className="input" type="datetime-local" value={slot}
                        onChange={(e) => setSlots((current) => current.map((value, i) => i === index ? e.target.value : value))} />
                      {slots.length > 1 && <button type="button" className="btn-ghost" onClick={() => setSlots((current) => current.filter((_, i) => i !== index))}>Remove</button>}
                    </div>
                  ))}
                </div>
                {slots.length < 3 && <button type="button" className="btn-ghost mt-2" onClick={() => setSlots((current) => [...current, ''])}>Add a time</button>}
              </div>
            </>
          )}
          {type === 'FIELD_REQUEST' && (
            <div className="rounded-lg border border-violet-200 bg-violet-50 p-3">
              <p className="mb-2 text-sm font-medium text-violet-900">Select only allowlisted fields. The student must re-approve the complete sharing snapshot.</p>
              <div className="grid gap-2 sm:grid-cols-2">
                {SHAREABLE_FIELDS.map((field) => (
                  <label key={field.key} className="flex items-center gap-2 text-sm">
                    <input type="checkbox" checked={requestedFields.includes(field.key)}
                      onChange={(e) => setRequestedFields((current) => e.target.checked
                        ? [...current, field.key] : current.filter((key) => key !== field.key))} />
                    {field.label}
                  </label>
                ))}
              </div>
              {newFieldsNeedingValues.map((field) => (
                <label key={field} className="mt-3 block">
                  <span className="label">{FIELD_LABEL[field]} value</span>
                  <input className="input" value={fieldValues[field] || ''}
                    onChange={(e) => setFieldValues((current) => ({ ...current, [field]: e.target.value }))} />
                </label>
              ))}
            </div>
          )}
          <button type="submit" className="btn-primary" disabled={busy || !body.trim()
            || (type === 'FIELD_REQUEST' && requestedFields.length === 0)
            || (type === 'VISIT_INVITE' && slots.every((slot) => !slot))}>
            {busy ? 'Sending…' : 'Send request'}
          </button>
        </form>
      </section>

      <section className="card mt-6 space-y-3">
        <div>
          <h2 className="font-semibold text-navy">Request thread</h2>
          <p className="text-xs text-slate-500">Only staff in your department can view this thread while consent remains valid.</p>
        </div>
        {thread.length === 0 ? <p className="text-sm text-slate-500">No requests yet.</p> : thread.map((request) => (
          <article key={request.id} className="rounded-lg border border-slate-100 p-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="font-medium text-navy">{request.type.replaceAll('_', ' ')}</p>
              <StatusBadge status={request.status} />
            </div>
            <p className="mt-1 whitespace-pre-wrap text-sm text-slate-700">{request.body}</p>
            {request.officeLocation && <p className="text-sm text-slate-600">Location: {request.officeLocation}</p>}
            {request.proposedSlots?.length > 0 && (
              <p className="mt-1 text-sm text-slate-600">Proposed: {request.proposedSlots.map(fmtDate).join(' · ')}</p>
            )}
            <p className="mt-1 text-xs text-slate-400">Created {fmtDate(request.createdAt)} · expires {fmtDate(request.expiresAt)}</p>
            {request.responses?.map((response) => (
              <div key={response.id} className="mt-2 border-l-2 border-sky-300 pl-3 text-sm">
                <p className="font-medium">{response.kind.replaceAll('_', ' ')}</p>
                {response.chosenSlot && <p>{fmtDate(response.chosenSlot)}</p>}
                {response.body && <p className="whitespace-pre-wrap">{response.body}</p>}
                <p className="text-xs text-slate-400">{fmtDate(response.createdAt)}</p>
              </div>
            ))}
          </article>
        ))}
      </section>

      <section className="card mt-6 space-y-3">
        <div>
          <h2 className="font-semibold text-navy">Outcome</h2>
          <p className="text-xs text-slate-500">The student will see this outcome. Notifications and audit records contain no free-text note.</p>
        </div>
        <form className="grid gap-3 md:grid-cols-2" onSubmit={setOutcomeRequest}>
          <label>
            <span className="label">Outcome</span>
            <select className="input" value={outcome} onChange={(e) => setOutcome(e.target.value)}>
              {OUTCOMES.map((value) => <option key={value} value={value}>{value.replaceAll('_', ' ')}</option>)}
            </select>
          </label>
          <label>
            <span className="label">Reason template code</span>
            <input className="input" required maxLength={80} pattern="[A-Z0-9_]{2,80}"
              value={reasonTemplate} onChange={(e) => setReasonTemplate(e.target.value)} />
          </label>
          <label className="md:col-span-2">
            <span className="label">Optional note (max 300)</span>
            <textarea className="input min-h-20" maxLength={300} value={outcomeNote}
              onChange={(e) => setOutcomeNote(e.target.value)} placeholder="Do not include personal contact details." />
          </label>
          <button type="submit" className="btn-green md:col-span-2" disabled={busy || t.status === 'DONE'}>
            {busy ? 'Saving…' : 'Set outcome and complete task'}
          </button>
        </form>
      </section>
    </>
  )
}
