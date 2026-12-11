import { Construction } from 'lucide-react'
import { PageHeader } from '../components/ui'

export default function Placeholder({ title, prompt }) {
  return (
    <>
      <PageHeader eyebrow="Coming next" title={title} />
      <div className="card flex items-center gap-3 text-slate-600">
        <Construction className="text-amber-500" />
        This screen is part of the remaining 30%. Build it with {prompt} in PROMPTS.md.
      </div>
    </>
  )
}
