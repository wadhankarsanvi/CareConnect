import { useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { HeartHandshake } from 'lucide-react'
import { useAuth } from '../auth/AuthContext'
import { errorMessage } from '../api/client'
import { DEMO_ACCOUNTS, DEMO_PASSWORD, HOME_BY_ROLE } from '../constants'
import { ErrorBox } from '../components/ui'

export default function Login() {
  const { user, login } = useAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  if (user) return <Navigate to={HOME_BY_ROLE[user.role]} replace />

  const submit = async (e) => {
    e.preventDefault()
    setBusy(true); setError('')
    try {
      const u = await login(email, password)
      navigate(HOME_BY_ROLE[u.role])
    } catch (err) { setError(errorMessage(err)) } finally { setBusy(false) }
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-navy p-4">
      <div className="w-full max-w-md rounded-2xl bg-white p-8 shadow-xl">
        <div className="mb-6 flex items-center gap-2 text-xl font-bold text-navy">
          <HeartHandshake className="text-brand" /> CareConnect
        </div>
        <p className="mb-6 text-sm text-slate-600">One support request. Every department joined up. You control what is shared.</p>
        <ErrorBox message={error} />
        <form onSubmit={submit} className="space-y-4">
          <div><label className="label">Email</label>
            <input className="input" type="email" value={email} onChange={(e) => setEmail(e.target.value)} required /></div>
          <div><label className="label">Password</label>
            <input className="input" type="password" value={password} onChange={(e) => setPassword(e.target.value)} required /></div>
          <button className="btn-primary w-full justify-center" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
        </form>
        <div className="mt-6 border-t pt-4">
          <p className="mb-2 text-xs font-semibold uppercase text-slate-500">Demo accounts (synthetic data)</p>
          <div className="flex flex-wrap gap-2">
            {DEMO_ACCOUNTS.map(([e, label]) => (
              <button key={e} type="button" className="rounded-full bg-slate-100 px-3 py-1 text-xs hover:bg-slate-200"
                onClick={() => { setEmail(e); setPassword(DEMO_PASSWORD) }}>{label}</button>
            ))}
          </div>
        </div>
      </div>
    </div>
  )
}
