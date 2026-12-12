import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ShieldCheck, ShieldX } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { Empty, ErrorBox, PageHeader, Spinner, StatusBadge, fmtDate } from '../../components/ui'

export default function IdentityQueue() {
  const [requests, setRequests] = useState(null)
  const [error, setError] = useState('')
  const [busyId, setBusyId] = useState(null)

  const load = () =>
    api.get('/identity/requests').then((r) => setRequests(r.data)).catch((e) => setError(errorMessage(e)))

  useEffect(() => { load() }, [])

  const decide = async (id, decision) => {
    setBusyId(id); setError('')
    try {
      await api.post(`/identity/requests/${id}/decision`, { decision })
      await load()
    } catch (e) { setError(errorMessage(e)) } finally { setBusyId(null) }
  }

  if (!requests) return <><ErrorBox message={error} /><Spinner /></>

  return (
    <>
      <PageHeader eyebrow="Identity office" title="Identity access requests" />
      <p className="mb-4 text-sm text-slate-500">
        Review coordinator requests to reveal a student&apos;s identity. Approved reveals expire after 24 hours.
      </p>
      <ErrorBox message={error} />
      {requests.length === 0 ? <Empty>No identity requests yet.</Empty> : (
        <div className="space-y-3">
          {requests.map((r) => (
            <div key={r.id} className="card space-y-3">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <Link to={`/identity/requests/${r.id}`} className="font-semibold text-navy hover:underline">
                    Case {r.caseCode} · requested by {r.requesterName}
                  </Link>
                  <p className="text-xs text-slate-500">Requested {fmtDate(r.createdAt)}</p>
                </div>
                <StatusBadge status={r.status} />
              </div>
              <p className="rounded-lg bg-slate-50 p-3 text-sm text-slate-800">{r.reason}</p>
              <div className="flex flex-wrap items-center justify-between gap-2">
                <Link to={`/identity/requests/${r.id}`} className="text-xs font-medium text-sky-700 hover:underline">
                  View details
                </Link>
                {r.status === 'PENDING' && (
                  <div className="flex gap-2">
                    <button
                      className="btn-green"
                      disabled={busyId === r.id}
                      onClick={() => decide(r.id, 'APPROVE')}
                    >
                      <ShieldCheck size={16} /> Approve
                    </button>
                    <button
                      className="btn-danger"
                      disabled={busyId === r.id}
                      onClick={() => decide(r.id, 'REJECT')}
                    >
                      <ShieldX size={16} /> Reject
                    </button>
                  </div>
                )}
              </div>
            </div>
          ))}
        </div>
      )}
    </>
  )
}
