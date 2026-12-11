import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import api, { errorMessage } from '../../api/client'
import { CATEGORIES } from '../../constants'
import { ErrorBox, PageHeader } from '../../components/ui'

export default function NewCase() {
  const navigate = useNavigate()
  const [form, setForm] = useState({ category: 'ACADEMIC_SUPPORT', summary: '', preferredContact: 'IN_APP' })
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true); setError('')
    try {
      const { data } = await api.post('/student/cases', form)
      navigate(`/student/cases/${data.caseId}`)
    } catch (err) { setError(errorMessage(err)) } finally { setBusy(false) }
  }

  return (
    <>
      <PageHeader eyebrow="Student" title="Raise a support request" />
      <form onSubmit={submit} className="card max-w-2xl space-y-4">
        <ErrorBox message={error} />
        <div><label className="label">What is it mainly about?</label>
          <select className="input" value={form.category} onChange={set('category')}>
            {CATEGORIES.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
          </select></div>
        <div><label className="label">Describe what you need help with</label>
          <textarea className="input min-h-32" value={form.summary} onChange={set('summary')} minLength={10} maxLength={2000} required
            placeholder="e.g. My semester registration is blocked because of an unpaid fee I already paid." />
          <p className="mt-1 text-xs text-slate-500">Nothing is shared with any department until you approve it.</p></div>
        <div><label className="label">Preferred contact</label>
          <select className="input" value={form.preferredContact} onChange={set('preferredContact')}>
            <option value="IN_APP">In app</option><option value="EMAIL">Email</option><option value="PHONE">Phone</option>
          </select></div>
        <button className="btn-primary" disabled={busy}>{busy ? 'Submitting…' : 'Submit request'}</button>
      </form>
    </>
  )
}
