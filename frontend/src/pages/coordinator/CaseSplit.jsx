import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import { Plus, Trash2, Sparkles, KeyRound, ChevronDown, ChevronUp, AlertTriangle } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { SHAREABLE_FIELDS } from '../../constants'
import { ErrorBox, PageHeader, Spinner, StatusBadge, fmtDate } from '../../components/ui'

const blankTask = () => ({ departmentCode: '', taskType: '', purpose: '', requestedFields: ['caseCode', 'issueSummary'], fieldValues: {}, dueInDays: 5 })

const CLOSED_TASK_STATUSES = new Set(['DONE', 'DECLINED', 'REVOKED'])

function FieldSelector({ requestedFields, fieldValues, onToggle, onValueChange }) {
  return (
    <div className="grid gap-2 sm:grid-cols-2">
      {SHAREABLE_FIELDS.map((f) => {
        const on = requestedFields.includes(f.key)
        return (
          <div key={f.key} className={`rounded-lg border p-2 text-sm ${on ? 'border-navy bg-slate-50' : 'border-slate-200'}`}>
            <label className="flex items-center gap-2">
              <input type="checkbox" checked={on} onChange={() => onToggle(f.key)} /> {f.label}
            </label>
            {on && (!f.auto || f.editable) && (
              <input
                className="input mt-2"
                placeholder={f.auto ? 'Optional: redacted summary' : 'Value (required)'}
                value={fieldValues[f.key] || ''}
                onChange={(e) => onValueChange(f.key, e.target.value)}
              />
            )}
          </div>
        )
      })}
    </div>
  )
}

export default function CaseSplit() {
  const { caseId } = useParams()
  const [c, setCase] = useState(null)
  const [departments, setDepartments] = useState([])
  const [drafts, setDrafts] = useState([blankTask()])
  const [error, setError] = useState('')
  const [ok, setOk] = useState('')
  const [busy, setBusy] = useState(false)
  const [idRequests, setIdRequests] = useState([])
  const [idReason, setIdReason] = useState('')
  const [idBusy, setIdBusy] = useState(false)
  const [idError, setIdError] = useState('')
  const [revealed, setRevealed] = useState({})
  const [editingTaskId, setEditingTaskId] = useState(null)
  const [editDraft, setEditDraft] = useState({ purpose: '', requestedFields: ['caseCode', 'issueSummary'], fieldValues: {} })
  const [editBusy, setEditBusy] = useState(false)
  const [editError, setEditError] = useState('')
  const [aiBusy, setAiBusy] = useState(false)
  const [aiError, setAiError] = useState('')
  const [aiSummary, setAiSummary] = useState('')
  const [summaryBusy, setSummaryBusy] = useState(false)

  const load = () => api.get(`/coordinator/cases/${caseId}`).then((r) => setCase(r.data)).catch((e) => setError(errorMessage(e)))
  const loadIdRequests = () =>
    api.get('/identity/requests')
      .then((r) => setIdRequests(r.data.filter((x) => x.caseId === caseId)))
      .catch(() => {})

  useEffect(() => {
    load()
    loadIdRequests()
    api.get('/coordinator/departments').then((r) => setDepartments(r.data))
  }, [caseId])

  const update = (i, patch) => setDrafts(drafts.map((d, j) => (j === i ? { ...d, ...patch } : d)))
  const toggleField = (i, key) => {
    const f = drafts[i].requestedFields
    update(i, { requestedFields: f.includes(key) ? f.filter((x) => x !== key) : [...f, key] })
  }

  const submit = async () => {
    setBusy(true); setError(''); setOk('')
    try {
      const tasks = drafts.map((d) => ({ ...d, dueInDays: Number(d.dueInDays) || 5 }))
      await api.post(`/coordinator/cases/${caseId}/tasks`, { tasks })
      setOk(`${tasks.length} task(s) created. The student must approve sharing before departments can see them.`)
      setDrafts([blankTask()])
      await load()
    } catch (e) { setError(errorMessage(e)) } finally { setBusy(false) }
  }

  const submitIdentityRequest = async () => {
    setIdBusy(true); setIdError('')
    try {
      await api.post('/identity/requests', { caseId, reason: idReason })
      setIdReason('')
      await loadIdRequests()
    } catch (e) { setIdError(errorMessage(e)) } finally { setIdBusy(false) }
  }

  const revealIdentity = async (reqId) => {
    setIdError('')
    try {
      const { data } = await api.get(`/identity/requests/${reqId}/identity`)
      setRevealed((prev) => ({ ...prev, [reqId]: data }))
    } catch (e) { setIdError(errorMessage(e)) }
  }

  const toggleEditTask = (t) => {
    setEditError('')
    if (editingTaskId === t.id) {
      setEditingTaskId(null)
      return
    }
    setEditingTaskId(t.id)
    setEditDraft({ purpose: t.purpose || '', requestedFields: ['caseCode', 'issueSummary'], fieldValues: {} })
  }

  const toggleEditField = (key) => {
    const f = editDraft.requestedFields
    setEditDraft({ ...editDraft, requestedFields: f.includes(key) ? f.filter((x) => x !== key) : [...f, key] })
  }

  const submitEditTask = async (taskId) => {
    setEditBusy(true); setEditError(''); setOk('')
    try {
      await api.patch(`/coordinator/tasks/${taskId}`, editDraft)
      setEditingTaskId(null)
      setOk('Shared fields updated. The student must re-approve before the department can see the task.')
      await load()
    } catch (e) { setEditError(errorMessage(e)) } finally { setEditBusy(false) }
  }

  const suggestWithAi = async () => {
    setAiBusy(true); setAiError('')
    try {
      const { data } = await api.post('/coordinator/ai/task-suggestions', { caseId })
      const suggestions = (data.suggestions || []).map((s) => ({
        departmentCode: s.departmentCode,
        taskType: s.taskType,
        purpose: s.purpose,
        requestedFields: s.requestedFields,
        fieldValues: {},
        dueInDays: 5,
        aiDraft: true,
      }))
      if (suggestions.length === 0) {
        setAiError('No valid task suggestions were returned — create tasks manually.')
      } else {
        setDrafts((prev) => [...prev, ...suggestions])
      }
    } catch (e) { setAiError(errorMessage(e)) } finally { setAiBusy(false) }
  }

  const summarizeWithAi = async () => {
    setSummaryBusy(true); setAiError('')
    try {
      const { data } = await api.post('/coordinator/ai/case-summary', { caseId })
      setAiSummary(data.summary || '')
    } catch (e) { setAiError(errorMessage(e)) } finally { setSummaryBusy(false) }
  }

  if (!c) return <><ErrorBox message={error} /><Spinner /></>

  return (
    <>
      <PageHeader eyebrow={`Case ${c.caseCode} · ${c.category}`} title="Review & split into tasks" action={<StatusBadge status={c.status} />} />
      <div className="grid gap-6 lg:grid-cols-5">
        <div className="space-y-4 lg:col-span-2">
          <div className="card space-y-2">
            <div className="flex items-center justify-between gap-2">
              <p className="text-xs font-semibold uppercase text-slate-500">Student request</p>
              <button type="button" className="btn-ghost py-1 text-xs" disabled={summaryBusy} onClick={summarizeWithAi}>
                <Sparkles size={13} /> {summaryBusy ? 'Summarizing…' : 'Summarize with AI'}
              </button>
            </div>
            <p className="whitespace-pre-wrap text-sm">{c.summary}</p>
            <p className="text-xs text-slate-500">Submitted {fmtDate(c.createdAt)} · contact: {c.preferredContact}</p>
            {aiSummary && (
              <div className="rounded-lg border border-violet-200 bg-violet-50/70 p-3 text-xs text-slate-800">
                <p className="mb-1 font-semibold text-violet-900">AI summary</p>
                <p className="whitespace-pre-wrap leading-relaxed">{aiSummary}</p>
              </div>
            )}
          </div>
          <div className="card">
            <p className="mb-2 text-xs font-semibold uppercase text-slate-500">Existing tasks</p>
            {c.tasks.length === 0 ? <p className="text-sm text-slate-500">None yet.</p> : c.tasks.map((t) => {
              const editable = !CLOSED_TASK_STATUSES.has(t.status)
              const expanded = editingTaskId === t.id
              return (
                <div key={t.id} className="border-b py-2 text-sm last:border-0">
                  <div className="flex items-center justify-between gap-2">
                    <span>{t.departmentName} — {t.taskType}</span>
                    <div className="flex items-center gap-2">
                      <StatusBadge status={t.status} />
                      {editable && (
                        <button
                          type="button"
                          onClick={() => toggleEditTask(t)}
                          className="inline-flex items-center gap-1 rounded px-2 py-1 text-xs font-medium text-navy hover:bg-slate-100"
                        >
                          Edit shared fields {expanded ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
                        </button>
                      )}
                    </div>
                  </div>
                  {expanded && (
                    <div className="mt-3 space-y-3 rounded-lg border border-slate-200 bg-slate-50/60 p-3">
                      <div className="flex items-start gap-2 rounded-md border border-amber-200 bg-amber-50 p-2 text-xs text-amber-900">
                        <AlertTriangle size={14} className="mt-0.5 shrink-0" />
                        <span>Saving changes creates a new snapshot version and revokes department access until the student re-approves.</span>
                      </div>
                      <ErrorBox message={editError} />
                      <div>
                        <label className="label">Purpose</label>
                        <input
                          className="input"
                          value={editDraft.purpose}
                          onChange={(e) => setEditDraft({ ...editDraft, purpose: e.target.value })}
                        />
                      </div>
                      <div>
                        <label className="label">Minimum fields to share</label>
                        <FieldSelector
                          requestedFields={editDraft.requestedFields}
                          fieldValues={editDraft.fieldValues}
                          onToggle={toggleEditField}
                          onValueChange={(k, v) => setEditDraft({ ...editDraft, fieldValues: { ...editDraft.fieldValues, [k]: v } })}
                        />
                      </div>
                      <div className="flex gap-2">
                        <button className="btn-primary text-xs" disabled={editBusy} onClick={() => submitEditTask(t.id)}>
                          {editBusy ? 'Saving…' : 'Save & request re-consent'}
                        </button>
                        <button className="btn-ghost text-xs" onClick={() => setEditingTaskId(null)}>Cancel</button>
                      </div>
                    </div>
                  )}
                </div>
              )
            })}
          </div>
          <div className="card space-y-3">
            <div className="flex items-center gap-2">
              <KeyRound size={15} className="text-navy" />
              <p className="text-xs font-semibold uppercase text-slate-500">Request identity</p>
            </div>
            <ErrorBox message={idError} />
            <textarea
              className="input min-h-[72px]"
              placeholder="Justification (min 20 characters)…"
              value={idReason}
              onChange={(e) => setIdReason(e.target.value)}
            />
            <button
              className="btn-ghost w-full justify-center"
              disabled={idBusy || idReason.trim().length < 20}
              onClick={submitIdentityRequest}
            >
              {idBusy ? 'Submitting…' : 'Request identity'}
            </button>
            {idRequests.length > 0 && (
              <div className="space-y-2 border-t pt-2">
                {idRequests.map((r) => (
                  <div key={r.id} className="rounded-lg border border-slate-200 p-2.5 text-xs space-y-1.5">
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-slate-500">{fmtDate(r.createdAt)}</span>
                      <StatusBadge status={r.status} />
                    </div>
                    <p className="text-slate-700">{r.reason}</p>
                    {r.status === 'APPROVED' && (
                      revealed[r.id] ? (
                        <div className="rounded bg-green-50 p-2 text-green-900">
                          <p className="font-semibold">Student identity: {revealed[r.id].identityKey}</p>
                          <p className="text-[11px] text-green-700">Expires {fmtDate(revealed[r.id].expiresAt)}</p>
                        </div>
                      ) : (
                        <button className="btn-green py-1 text-xs" onClick={() => revealIdentity(r.id)}>
                          Reveal identity
                        </button>
                      )
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>

        <div className="space-y-4 lg:col-span-3">
          <ErrorBox message={error} />
          <ErrorBox message={aiError} />
          {ok && <div className="rounded-lg border border-green-200 bg-green-50 p-3 text-sm text-green-800">{ok}</div>}
          <button className="btn-ghost" disabled={aiBusy} onClick={suggestWithAi}>
            <Sparkles size={16} /> {aiBusy ? 'Suggesting tasks…' : 'Suggest tasks with AI'}
          </button>
          {drafts.map((d, i) => (
            <div key={i} className="card space-y-3">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <p className="font-semibold text-navy">Task {i + 1}</p>
                  {d.aiDraft && (
                    <span className="rounded-full bg-violet-100 px-2.5 py-0.5 text-xs font-semibold text-violet-800">
                      AI draft - review before creating
                    </span>
                  )}
                </div>
                {drafts.length > 1 && <button onClick={() => setDrafts(drafts.filter((_, j) => j !== i))} className="text-slate-400 hover:text-red-600"><Trash2 size={16} /></button>}
              </div>
              <div className="grid gap-3 sm:grid-cols-3">
                <div><label className="label">Department</label>
                  <select className="input" value={d.departmentCode} onChange={(e) => update(i, { departmentCode: e.target.value })}>
                    <option value="">Select…</option>
                    {departments.map((x) => <option key={x.code} value={x.code}>{x.name}</option>)}
                  </select></div>
                <div><label className="label">Task type</label>
                  <input className="input" placeholder="FEE_STATUS_REVIEW" value={d.taskType} onChange={(e) => update(i, { taskType: e.target.value })} /></div>
                <div><label className="label">Due in (days)</label>
                  <input className="input" type="number" min="1" max="60" value={d.dueInDays} onChange={(e) => update(i, { dueInDays: e.target.value })} /></div>
              </div>
              <div><label className="label">Purpose (shown to the student)</label>
                <input className="input" placeholder="Review the student's fee status" value={d.purpose} onChange={(e) => update(i, { purpose: e.target.value })} /></div>
              <div>
                <label className="label">Minimum fields to share</label>
                <FieldSelector
                  requestedFields={d.requestedFields}
                  fieldValues={d.fieldValues}
                  onToggle={(key) => toggleField(i, key)}
                  onValueChange={(k, v) => update(i, { fieldValues: { ...d.fieldValues, [k]: v } })}
                />
              </div>
            </div>
          ))}
          <div className="flex gap-2">
            <button className="btn-ghost" onClick={() => setDrafts([...drafts, blankTask()])}><Plus size={16} /> Add another department</button>
            <button className="btn-primary" disabled={busy} onClick={submit}>{busy ? 'Creating…' : 'Create tasks & request consent'}</button>
          </div>
        </div>
      </div>
    </>
  )
}
