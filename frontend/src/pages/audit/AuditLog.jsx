import { useEffect, useState } from 'react'
import { Download, Search, RotateCcw } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { Empty, ErrorBox, PageHeader, Spinner, fmtDate } from '../../components/ui'

const ACTIONS = [
  'LOGIN',
  'LOGIN_FAILED',
  'CASE_CREATED',
  'TASK_CREATED',
  'TASK_FIELDS_CHANGED',
  'TASK_VIEWED',
  'TASK_STATUS_CHANGED',
  'TASK_ACCESS_DENIED',
  'CONSENT_APPROVE',
  'CONSENT_DECLINE',
  'CONSENT_WITHDRAWN',
  'IDENTITY_REQUESTED',
  'IDENTITY_APPROVED',
  'IDENTITY_REJECTED',
  'IDENTITY_REVEALED',
  'IDENTITY_LOOKUP_DENIED',
  'AI_SUGGESTIONS_GENERATED',
  'AUDIT_VIEWED',
]

function actionColor(action) {
  if (!action) return 'bg-slate-100 text-slate-700'
  if (action.startsWith('CONSENT_')) return 'bg-violet-100 text-violet-800'
  if (action.startsWith('TASK_')) return 'bg-sky-100 text-sky-800'
  if (action.startsWith('IDENTITY_')) return 'bg-amber-100 text-amber-800'
  if (action === 'LOGIN') return 'bg-green-100 text-green-800'
  if (action === 'LOGIN_FAILED') return 'bg-red-100 text-red-800'
  return 'bg-slate-100 text-slate-700'
}

const csvCell = (v) => `"${String(v ?? '').replaceAll('"', '""')}"`

export default function AuditLog() {
  const [filters, setFilters] = useState({ action: '', targetId: '', from: '', to: '' })
  const [applied, setApplied] = useState({ action: '', targetId: '', from: '', to: '' })
  const [page, setPage] = useState(0)
  const [data, setData] = useState(null)
  const [error, setError] = useState('')
  const size = 25

  useEffect(() => {
    const params = { page, size }
    if (applied.action) params.action = applied.action
    if (applied.targetId.trim()) params.targetId = applied.targetId.trim()
    if (applied.from) params.from = new Date(applied.from).toISOString()
    if (applied.to) params.to = new Date(applied.to).toISOString()

    setError('')
    api.get('/audit/events', { params })
      .then((r) => setData(r.data))
      .catch((e) => setError(errorMessage(e)))
  }, [applied, page])

  const applyFilters = (e) => {
    e.preventDefault()
    setPage(0)
    setApplied(filters)
  }

  const resetFilters = () => {
    const empty = { action: '', targetId: '', from: '', to: '' }
    setFilters(empty)
    setPage(0)
    setApplied(empty)
  }

  const exportCsv = () => {
    if (!data?.items?.length) return
    const headers = ['time', 'actorEmail', 'actorRole', 'action', 'targetType', 'targetId', 'metadata']
    const rows = data.items.map((e) => [
      e.createdAt,
      e.actorEmail || e.actorId || '',
      e.actorRole || '',
      e.action,
      e.targetType || '',
      e.targetId || '',
      JSON.stringify(e.metadata || {}),
    ])
    const csv = [headers.join(','), ...rows.map((r) => r.map(csvCell).join(','))].join('\n')
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `audit-events-page-${data.page + 1}.csv`
    a.click()
    URL.revokeObjectURL(url)
  }

  const totalPages = data ? Math.max(1, Math.ceil(data.total / data.size)) : 1

  return (
    <>
      <PageHeader
        eyebrow="Governance"
        title="Audit log"
        action={
          <button
            type="button"
            className="btn-ghost"
            disabled={!data?.items?.length}
            onClick={exportCsv}
          >
            <Download size={16} /> Export CSV
          </button>
        }
      />

      <form onSubmit={applyFilters} className="card mb-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
        <div>
          <label className="label">Action</label>
          <select
            className="input"
            value={filters.action}
            onChange={(e) => setFilters({ ...filters, action: e.target.value })}
          >
            <option value="">All actions</option>
            {ACTIONS.map((a) => <option key={a} value={a}>{a}</option>)}
          </select>
        </div>
        <div>
          <label className="label">Target ID</label>
          <input
            className="input"
            placeholder="UUID…"
            value={filters.targetId}
            onChange={(e) => setFilters({ ...filters, targetId: e.target.value })}
          />
        </div>
        <div>
          <label className="label">From</label>
          <input
            className="input"
            type="datetime-local"
            value={filters.from}
            onChange={(e) => setFilters({ ...filters, from: e.target.value })}
          />
        </div>
        <div>
          <label className="label">To</label>
          <input
            className="input"
            type="datetime-local"
            value={filters.to}
            onChange={(e) => setFilters({ ...filters, to: e.target.value })}
          />
        </div>
        <div className="flex items-end gap-2">
          <button type="submit" className="btn-primary flex-1 justify-center">
            <Search size={15} /> Filter
          </button>
          <button type="button" className="btn-ghost" onClick={resetFilters} title="Reset filters">
            <RotateCcw size={15} />
          </button>
        </div>
      </form>

      <ErrorBox message={error} />

      {!data ? <Spinner /> : data.items.length === 0 ? (
        <Empty>No audit events match these filters.</Empty>
      ) : (
        <div className="card overflow-hidden p-0">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs uppercase text-slate-500">
                <tr>
                  <th className="px-4 py-2.5">Time</th>
                  <th className="px-4 py-2.5">Actor</th>
                  <th className="px-4 py-2.5">Role</th>
                  <th className="px-4 py-2.5">Action</th>
                  <th className="px-4 py-2.5">Target</th>
                  <th className="px-4 py-2.5">Metadata</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {data.items.map((e) => (
                  <tr key={e.id} className="hover:bg-slate-50/70">
                    <td className="whitespace-nowrap px-4 py-2.5 text-xs text-slate-600">{fmtDate(e.createdAt)}</td>
                    <td className="px-4 py-2.5 text-xs text-slate-800">{e.actorEmail || e.actorId || '—'}</td>
                    <td className="whitespace-nowrap px-4 py-2.5 text-xs text-slate-500">{e.actorRole || '—'}</td>
                    <td className="whitespace-nowrap px-4 py-2.5">
                      <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${actionColor(e.action)}`}>
                        {e.action}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-4 py-2.5 text-xs text-slate-600" title={e.targetId || ''}>
                      {e.targetType || '—'}{e.targetId ? ` · ${e.targetId.slice(0, 8)}` : ''}
                    </td>
                    <td className="max-w-xs truncate px-4 py-2.5 font-mono text-xs text-slate-600"
                        title={JSON.stringify(e.metadata || {})}>
                      {JSON.stringify(e.metadata || {})}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="flex items-center justify-between border-t bg-slate-50/60 px-4 py-2.5 text-xs text-slate-600">
            <span>
              Page {data.page + 1} of {totalPages} · {data.total} event(s)
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                className="btn-ghost py-1 text-xs"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn-ghost py-1 text-xs"
                disabled={page + 1 >= totalPages}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  )
}
