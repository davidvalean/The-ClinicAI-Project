import { Link } from 'react-router'

// The ClinicAI mark: a red rounded square with a medical cross and a small "AI" dot.
export function LogoMark({ className = 'h-10 w-10' }) {
  return (
    <svg viewBox="0 0 64 64" className={className} aria-hidden="true">
      <rect width="64" height="64" rx="16" className="fill-brand-600" />
      <path d="M26 14h12v12h12v12H38v12H26V38H14V26h12z" fill="#fff" />
      <circle cx="47" cy="17" r="5" fill="#fff" />
    </svg>
  )
}

export default function Logo({ compact = false }) {
  return (
    <Link to="/" className="flex items-center gap-3" aria-label="ClinicAI - pagina principală">
      <LogoMark />
      {!compact && (
        <span className="leading-tight">
          <span className="block font-display text-2xl tracking-wide text-ink">
            Clinic<span className="text-brand-600">AI</span>
          </span>
          <span className="block text-[11px] uppercase tracking-[0.18em] text-muted">
            Clinică medicală
          </span>
        </span>
      )}
    </Link>
  )
}
