import { useState } from 'react'
import { Link } from 'react-router-dom'
import api, { errorMessage } from '../../api/client'
import { ErrorBox, StatusBadge, Toast, fmtDate } from '../../components/ui'

const LABEL = {
  INFO_REQUEST: 'Information request',
  VISIT_INVITE: 'Visit invitation',
  FIELD_REQUEST: 'Additional information requested',
  OUTCOME: 'Task outcome',
}

export default function StudentTaskRequests({ requests = [], onChanged }) {
  const [replies, setReplies] = useState({})
  const [busyId, setBusyId] = useState('')
  const [error, setError] = useState('')
  const [toast, setToast] = useState('')

  const respond = async (request, payload) => {
    setBusyId(request.id)
    setError('')
    try {
      await api.post(`/student/requests/${request.id}/respond`, payload)
      setReplies((current) => ({ ...current, [request.id]: '' }))
      setToast('Your response was sent.')
      setTimeout(() => setToast(''), 3000)
      await onChanged?.()
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusyId('')
    }
  }

  if (!requests.length) return null

  return (
    <section className="mb-8">
      <h2 className="mb-3 font-semibold text-navy">Action needed & request history</h2>
      <Toast message={toast} onClose={() => setToast('')} />
      <ErrorBox message={error} />
      <div className="space-y-3">
        {requests.map((request) => {
          const expired = request.status === 'PENDING' && new Date(request.expiresAt) <= new Date()
          const status = expired ? 'EXPIRED' : request.status
          const actionable = status === 'PENDING'
          return (
            <article key={request.id} className={`card ${actionable ? 'border-l-4 border-l-brand' : ''}`}>
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <p className="text-xs text-slate-500">
                    {request.departmentName} · <Link className="underline" to={`/student/cases/${request.caseId}`}>
                      {request.caseCode}
                    </Link>
                  </p>
                  <h3 className="font-semibold text-navy">{LABEL[request.type] || request.type}</h3>
                </div>
                <StatusBadge status={status} />
              </div>
              <p className="mt-2 whitespace-pre-wrap text-sm text-slate-700">{request.body}</p>
              {request.officeLocation && <p className="mt-1 text-sm text-slate-600">Location: {request.officeLocation}</p>}
              <p className="mt-2 text-xs text-slate-500">
                {actionable ? 'Please respond by ' : 'Expires '} {fmtDate(request.expiresAt)}
              </p>

              {request.type === 'VISIT_INVITE' && (
                <div className="mt-3 rounded-lg bg-sky-50 p-3 text-sm text-sky-900">
                  Please bring your student ID to the visit.
                </div>
              )}

              {actionable && request.type === 'VISIT_INVITE' && (
                <div className="mt-3 flex flex-wrap gap-2">
                  {(request.proposedSlots || []).map((slot) => (
                    <button key={slot} type="button" className="btn-primary" disabled={busyId === request.id}
                      onClick={() => respond(request, { kind: 'SLOT_CHOSEN', chosenSlot: slot })}>
                      {busyId === request.id ? 'Sending…' : `Choose ${fmtDate(slot)}`}
                    </button>
                  ))}
                  <button type="button" className="btn-ghost" disabled={busyId === request.id}
                    onClick={() => respond(request, { kind: 'SLOT_DECLINED' })}>
                    Decline slot
                  </button>
                </div>
              )}

              {actionable && request.type !== 'VISIT_INVITE' && (
                <div className="mt-3 space-y-2">
                  {request.type === 'FIELD_REQUEST' && (
                    <p className="text-xs text-violet-800">Review the updated consent card on your dashboard before sharing new fields.</p>
                  )}
                  <textarea className="input min-h-20" maxLength={500}
                    value={replies[request.id] || ''}
                    onChange={(e) => setReplies((current) => ({ ...current, [request.id]: e.target.value }))}
                    placeholder="Write a brief reply. Do not include personal contact details." />
                  <div className="flex items-center justify-between text-xs text-slate-500">
                    <span>{(replies[request.id] || '').length}/500</span>
                    <button type="button" className="btn-primary" disabled={busyId === request.id || !replies[request.id]?.trim()}
                      onClick={() => respond(request, { kind: 'REPLY', body: replies[request.id] })}>
                      {busyId === request.id ? 'Sending…' : 'Reply'}
                    </button>
                  </div>
                </div>
              )}

              {request.responses?.length > 0 && (
                <div className="mt-4 space-y-2 border-t border-slate-100 pt-3">
                  {request.responses.map((response) => (
                    <div key={response.id} className="rounded-lg bg-slate-50 p-3 text-sm">
                      <p className="font-medium text-slate-700">{response.kind.replaceAll('_', ' ')}</p>
                      {response.chosenSlot && <p>{fmtDate(response.chosenSlot)}</p>}
                      {response.body && <p className="mt-1 whitespace-pre-wrap">{response.body}</p>}
                      <p className="mt-1 text-xs text-slate-400">{fmtDate(response.createdAt)}</p>
                    </div>
                  ))}
                </div>
              )}
            </article>
          )
        })}
      </div>
    </section>
  )
}
