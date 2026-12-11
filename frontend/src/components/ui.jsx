import { AlertCircle, Loader2 } from 'lucide-react'

const STATUS_STYLE = {
  OPEN: 'bg-sky-100 text-sky-800',
  IN_PROGRESS: 'bg-amber-100 text-amber-800',
  DONE: 'bg-green-100 text-green-800',
  RESOLVED: 'bg-green-100 text-green-800',
  AWAITING_CONSENT: 'bg-violet-100 text-violet-800',
  DECLINED: 'bg-slate-200 text-slate-700',
  REVOKED: 'bg-red-100 text-red-800',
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
  <div className="rounded-xl border border-dashed border-slate-300 p-8 text-center text-sm text-slate-500">{children}</div>
)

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
