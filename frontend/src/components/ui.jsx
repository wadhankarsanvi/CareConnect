import { AlertCircle, CheckCircle2, Inbox, Loader2, X } from 'lucide-react'

const STATUS_STYLE = {
  OPEN: 'bg-sky-100 text-sky-800',
  IN_PROGRESS: 'bg-amber-100 text-amber-800',
  WAITING_ON_STUDENT: 'bg-orange-100 text-orange-800',
  DONE: 'bg-green-100 text-green-800',
  RESOLVED: 'bg-green-100 text-green-800',
  AWAITING_CONSENT: 'bg-violet-100 text-violet-800',
  DECLINED: 'bg-slate-200 text-slate-700',
  REVOKED: 'bg-red-100 text-red-800',
  PENDING: 'bg-amber-100 text-amber-800',
  EXPIRED: 'bg-slate-200 text-slate-700',
  APPROVED: 'bg-green-100 text-green-800',
  REJECTED: 'bg-red-100 text-red-800',
}

export const StatusBadge = ({ status }) => (
  <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${STATUS_STYLE[status] || 'bg-slate-100'}`}>
    {status?.replaceAll('_', ' ')}
  </span>
)

export const PageHeader = ({ eyebrow, title, action }) => (
  <div className="mb-6 flex flex-wrap items-end justify-between gap-3">
    <div>
      {eyebrow && <p className="text-xs font-bold uppercase tracking-wider text-slate-500">{eyebrow}</p>}
      <h1 className="text-2xl font-bold text-navy">{title}</h1>
    </div>
    {action}
  </div>
)

export const Spinner = () => (
  <div className="flex justify-center py-10 text-slate-400"><Loader2 className="animate-spin" /></div>
)

export const ErrorBox = ({ message }) =>
  message ? (
    <div className="mb-4 flex items-start gap-2 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">
      <AlertCircle size={18} className="mt-0.5 shrink-0" /> {message}
    </div>
  ) : null

export const Empty = ({ children }) => (
  <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-slate-300 bg-white/60 p-8 text-center text-sm text-slate-500">
    <div className="mb-3 flex h-12 w-12 items-center justify-center rounded-full bg-slate-100 text-slate-400">
      <Inbox size={22} />
    </div>
    <div>{children}</div>
  </div>
)

export const SkeletonList = ({ rows = 3 }) => (
  <div className="space-y-3" aria-busy="true">
    {Array.from({ length: rows }).map((_, i) => (
      <div key={i} className="card animate-pulse space-y-2">
        <div className="h-4 w-1/3 rounded bg-slate-200" />
        <div className="h-3 w-2/3 rounded bg-slate-100" />
      </div>
    ))}
  </div>
)

export const Toast = ({ message, onClose }) =>
  message ? (
    <div className="fixed bottom-4 right-4 z-50 flex items-center gap-2 rounded-xl border border-green-200 bg-green-50 px-4 py-3 text-sm font-medium text-green-900 shadow-lg">
      <CheckCircle2 size={18} className="shrink-0 text-green-600" />
      <span>{message}</span>
      {onClose && (
        <button type="button" onClick={onClose} className="ml-2 text-green-700 hover:text-green-900" aria-label="Dismiss">
          <X size={16} />
        </button>
      )}
    </div>
  ) : null

export const ConfirmModal = ({ open, title, message, confirmLabel = 'Confirm', danger = false, busy = false, onConfirm, onCancel }) => {
  if (!open) return null
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4" role="dialog" aria-modal="true">
      <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-5 shadow-xl">
        <h3 className="text-lg font-semibold text-navy">{title}</h3>
        <p className="mt-2 text-sm text-slate-600">{message}</p>
        <div className="mt-5 flex justify-end gap-2">
          <button type="button" className="btn-ghost" disabled={busy} onClick={onCancel}>Cancel</button>
          <button type="button" className={danger ? 'btn-danger' : 'btn-primary'} disabled={busy} onClick={onConfirm}>
            {busy ? 'Working…' : confirmLabel}
          </button>
        </div>
      </div>
    </div>
  )
}

export const fmtDate = (iso) => (iso ? new Date(iso).toLocaleString() : '—')

export const FieldTable = ({ fields, labels }) => (
  <dl className="divide-y divide-slate-100 rounded-lg border border-slate-200">
    {Object.entries(fields || {}).map(([k, v]) => (
      <div key={k} className="grid grid-cols-3 gap-2 px-3 py-2 text-sm">
        <dt className="font-medium text-slate-500">{labels?.[k] || k}</dt>
        <dd className="col-span-2 break-words text-slate-900">{String(v)}</dd>
      </div>
    ))}
  </dl>
)
