import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ArrowLeft, ShieldCheck, ShieldX } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { ErrorBox, PageHeader, Spinner, StatusBadge, fmtDate } from '../../components/ui'

export default function IdentityDetail() {
  const { requestId } = useParams()
  const [req, setReq] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const load = () =>
    api.get(`/identity/requests/${requestId}`).then((r) => setReq(r.data)).catch((e) => setError(errorMessage(e)))

  useEffect(() => { load() }, [requestId])

  const decide = async (decision) => {
    setBusy(true); setError('')
    try {
      const { data } = await api.post(`/identity/requests/${requestId}/decision`, { decision })
      setReq(data)
    } catch (e) { setError(errorMessage(e)) } finally { setBusy(false) }
  }

  if (!req) return <><ErrorBox message={error} /><Spinner /></>

  return (
    <>
      <Link to="/identity/requests" className="mb-4 inline-flex items-center gap-1 text-sm text-slate-600 hover:text-navy">
        <ArrowLeft size={16} /> Back to requests
      </Link>
      <PageHeader
        eyebrow={`Case ${req.caseCode}`}
        title="Identity access request"
        action={<StatusBadge status={req.status} />}
      />
      <ErrorBox message={error} />
      <div className="card space-y-4">
        <div className="grid gap-3 text-sm sm:grid-cols-2">
          <div>
            <p className="text-xs font-semibold uppercase text-slate-500">Requester</p>
            <p className="mt-1 text-slate-900">{req.requesterName}</p>
          </div>
          <div>
            <p className="text-xs font-semibold uppercase text-slate-500">Submitted</p>
            <p className="mt-1 text-slate-900">{fmtDate(req.createdAt)}</p>
          </div>
          {req.decidedAt && (
            <div>
              <p className="text-xs font-semibold uppercase text-slate-500">Decided</p>
              <p className="mt-1 text-slate-900">{fmtDate(req.decidedAt)}</p>
            </div>
          )}
        </div>
        <div>
          <p className="text-xs font-semibold uppercase text-slate-500">Justification</p>
          <p className="mt-1 whitespace-pre-wrap rounded-lg bg-slate-50 p-3 text-sm text-slate-800">{req.reason}</p>
        </div>
        {req.status === 'PENDING' && (
          <div className="flex gap-2 pt-2">
            <button className="btn-green" disabled={busy} onClick={() => decide('APPROVE')}>
              <ShieldCheck size={16} /> Approve
            </button>
            <button className="btn-danger" disabled={busy} onClick={() => decide('REJECT')}>
              <ShieldX size={16} /> Reject
            </button>
          </div>
        )}
      </div>
    </>
  )
}
