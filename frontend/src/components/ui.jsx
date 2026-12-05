import { Link } from 'react-router'
import Icon from './Icon'

// Shared building blocks, so every page looks the same.

const BUTTON_STYLES = {
  primary: 'bg-brand-600 text-white hover:bg-brand-700 shadow-sm',
  secondary: 'bg-white text-ink ring-1 ring-black/10 hover:bg-gray-50',
  ghost: 'text-ink hover:bg-black/5',
  danger: 'bg-white text-brand-700 ring-1 ring-brand-200 hover:bg-brand-50',
}

const BUTTON_BASE =
  'inline-flex items-center justify-center gap-2 rounded-full px-5 py-2.5 text-sm font-semibold transition disabled:cursor-not-allowed disabled:opacity-60'

export function Button({ variant = 'primary', className = '', loading = false, disabled = false, children, ...props }) {
  return (
    <button className={`${BUTTON_BASE} ${BUTTON_STYLES[variant]} ${className}`} disabled={loading || disabled} {...props}>
      {loading && <Spinner className="h-4 w-4 border-2" />}
      {children}
    </button>
  )
}

export function ButtonLink({ to, variant = 'primary', className = '', children }) {
  return (
    <Link to={to} className={`${BUTTON_BASE} ${BUTTON_STYLES[variant]} ${className}`}>
      {children}
    </Link>
  )
}

export function Card({ className = '', children }) {
  return <div className={`rounded-3xl bg-white p-6 shadow-sm ring-1 ring-black/5 ${className}`}>{children}</div>
}

export function Spinner({ className = 'h-8 w-8 border-[3px]' }) {
  return (
    <span
      className={`inline-block animate-spin rounded-full border-current border-r-transparent text-brand-600 ${className}`}
      role="status"
      aria-label="Se încarcă"
    />
  )
}

export function LoadingBlock({ text = 'Se încarcă...' }) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-16 text-muted">
      <Spinner />
      <p className="text-sm">{text}</p>
    </div>
  )
}

export function Alert({ type = 'error', children }) {
  const styles = {
    error: 'bg-brand-50 text-brand-800 ring-brand-200',
    success: 'bg-emerald-50 text-emerald-800 ring-emerald-200',
    info: 'bg-sky-50 text-sky-800 ring-sky-200',
  }
  const icon = { error: 'alert', success: 'check', info: 'sparkle' }[type]
  return (
    <div className={`flex items-start gap-3 rounded-2xl px-4 py-3 text-sm ring-1 ${styles[type]}`} role={type === 'error' ? 'alert' : 'status'}>
      <Icon name={icon} className="mt-0.5 h-5 w-5 shrink-0" />
      <div>{children}</div>
    </div>
  )
}

export function EmptyState({ icon = 'calendar', title, children, action }) {
  return (
    <div className="flex flex-col items-center rounded-3xl border border-dashed border-black/10 bg-white px-6 py-14 text-center">
      <span className="mb-4 grid h-14 w-14 place-items-center rounded-2xl bg-brand-50 text-brand-600">
        <Icon name={icon} className="h-7 w-7" />
      </span>
      <h3 className="text-lg font-semibold">{title}</h3>
      {children && <p className="mt-1 max-w-md text-sm text-muted">{children}</p>}
      {action && <div className="mt-6">{action}</div>}
    </div>
  )
}

export function PageHeader({ eyebrow, title, children }) {
  return (
    <div className="mb-8">
      {eyebrow && <p className="mb-2 text-sm font-semibold uppercase tracking-wider text-brand-600">{eyebrow}</p>}
      <h1 className="font-display text-3xl text-ink sm:text-4xl">{title}</h1>
      {children && <p className="mt-3 max-w-2xl text-muted">{children}</p>}
    </div>
  )
}
