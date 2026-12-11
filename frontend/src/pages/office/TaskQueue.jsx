import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Clock } from 'lucide-react'
import api, { errorMessage } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { Empty, ErrorBox, PageHeader, Spinner, StatusBadge, fmtDate } from '../../components/ui'

export default function TaskQueue() {
  const { user } = useAuth()
  const [tasks, setTasks] = useState(null)
  const [error, setError] = useState('')
  useEffect(() => { api.get('/office/tasks').then((r) => setTasks(r.data)).catch((e) => setError(errorMessage(e))) }, [])

  if (!tasks) return <><ErrorBox message={error} /><Spinner /></>
  return (
    <>
      <PageHeader eyebrow={user.departmentName} title="Department task queue" />
      <p className="mb-4 text-sm text-slate-500">Only tasks the student has explicitly approved for your department appear here.</p>
      {tasks.length === 0 ? <Empty>No authorised tasks right now.</Empty> : (
        <div className="space-y-3">
          {tasks.map((t) => (
            <Link key={t.id} to={`/office/tasks/${t.id}`} className="card flex flex-wrap items-center justify-between gap-3 hover:border-navy/40">
              <div>
                <p className="font-semibold text-navy">{t.reference} · {t.taskType}</p>
                <p className="text-sm text-slate-600">{t.purpose}</p>
                <p className={`flex items-center gap-1 text-xs ${t.overdue ? 'font-semibold text-red-600' : 'text-slate-500'}`}>
                  <Clock size={12} /> Due {fmtDate(t.dueAt)}{t.overdue && ' · OVERDUE'}
                </p>
              </div>
              <StatusBadge status={t.status} />
            </Link>
          ))}
        </div>
      )}
    </>
  )
}
