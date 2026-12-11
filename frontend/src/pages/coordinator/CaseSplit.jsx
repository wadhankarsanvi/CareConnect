import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import { Plus, Trash2, Sparkles } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { SHAREABLE_FIELDS } from '../../constants'
import { ErrorBox, PageHeader, Spinner, StatusBadge, fmtDate } from '../../components/ui'

const blankTask = () => ({ departmentCode: '', taskType: '', purpose: '', requestedFields: ['caseCode', 'issueSummary'], fieldValues: {}, dueInDays: 5 })

export default function CaseSplit() {
  const { caseId } = useParams()
  const [c, setCase] = useState(null)
  const [departments, setDepartments] = useState([])
  const [drafts, setDrafts] = useState([blankTask()])
  const [error, setError] = useState('')
  const [ok, setOk] = useState('')
  const [busy, setBusy] = useState(false)

  const load = () => api.get(`/coordinator/cases/${caseId}`).then((r) => setCase(r.data)).catch((e) => setError(errorMessage(e)))
  useEffect(() => {
    load()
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

  if (!c) return <><ErrorBox message={error} /><Spinner /></>

  return (
    <>
      <PageHeader eyebrow={`Case ${c.caseCode} · ${c.category}`} title="Review & split into tasks" action={<StatusBadge status={c.status} />} />
      <div className="grid gap-6 lg:grid-cols-5">
        <div className="space-y-4 lg:col-span-2">
          <div className="card">
            <p className="text-xs font-semibold uppercase text-slate-500">Student request</p>
            <p className="mt-2 whitespace-pre-wrap text-sm">{c.summary}</p>
            <p className="mt-2 text-xs text-slate-500">Submitted {fmtDate(c.createdAt)} · contact: {c.preferredContact}</p>
          </div>
          <div className="card">
            <p className="mb-2 text-xs font-semibold uppercase text-slate-500">Existing tasks</p>
            {c.tasks.length === 0 ? <p className="text-sm text-slate-500">None yet.</p> : c.tasks.map((t) => (
              <div key={t.id} className="flex items-center justify-between border-b py-2 text-sm last:border-0">
                <span>{t.departmentName} — {t.taskType}</span><StatusBadge status={t.status} />
              </div>
            ))}
          </div>
        </div>

        <div className="space-y-4 lg:col-span-3">
          <ErrorBox message={error} />
          {ok && <div className="rounded-lg border border-green-200 bg-green-50 p-3 text-sm text-green-800">{ok}</div>}
          <button className="btn-ghost" disabled title="Remaining work: PROMPTS.md, Prompt 4">
            <Sparkles size={16} /> Suggest tasks with AI (coming soon)
          </button>
          {drafts.map((d, i) => (
            <div key={i} className="card space-y-3">
              <div className="flex items-center justify-between">
                <p className="font-semibold text-navy">Task {i + 1}</p>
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
                <div className="grid gap-2 sm:grid-cols-2">
                  {SHAREABLE_FIELDS.map((f) => {
                    const on = d.requestedFields.includes(f.key)
                    return (
                      <div key={f.key} className={`rounded-lg border p-2 text-sm ${on ? 'border-navy bg-slate-50' : 'border-slate-200'}`}>
                        <label className="flex items-center gap-2">
                          <input type="checkbox" checked={on} onChange={() => toggleField(i, f.key)} /> {f.label}
                        </label>
                        {on && (!f.auto || f.editable) && (
                          <input className="input mt-2" placeholder={f.auto ? 'Optional: redacted summary' : 'Value (required)'}
                            value={d.fieldValues[f.key] || ''}
                            onChange={(e) => update(i, { fieldValues: { ...d.fieldValues, [f.key]: e.target.value } })} />
                        )}
                      </div>
                    )
                  })}
                </div>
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
