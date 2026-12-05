// Decorative SVG scenes for the home page cards. Drawn by hand, no external images.

export function ChatIllustration({ className = 'h-full w-full' }) {
  return (
    <svg viewBox="0 0 300 300" className={className} aria-hidden="true">
      <circle cx="240" cy="60" r="70" fill="#ffffff14" />
      <circle cx="40" cy="250" r="90" fill="#ffffff10" />
      <rect x="40" y="70" width="170" height="64" rx="22" fill="#fff" />
      <path d="M62 134l-6 22 26-22z" fill="#fff" />
      <rect x="60" y="90" width="110" height="8" rx="4" fill="#f7a1ac" />
      <rect x="60" y="108" width="80" height="8" rx="4" fill="#fbccd2" />
      <rect x="100" y="160" width="160" height="70" rx="22" fill="#ffffff30" />
      <path d="M240 230l8 22-30-22z" fill="#ffffff30" />
      <rect x="120" y="180" width="100" height="8" rx="4" fill="#fff" />
      <rect x="120" y="198" width="120" height="8" rx="4" fill="#ffffffaa" />
      <path d="M230 82l5 14 14 5-14 5-5 14-5-14-14-5 14-5z" fill="#fff" />
      <path d="M262 120l3 8 8 3-8 3-3 8-3-8-8-3 8-3z" fill="#fff" />
    </svg>
  )
}

export function CalendarIllustration({ className = 'h-full w-full' }) {
  return (
    <svg viewBox="0 0 300 300" className={className} aria-hidden="true">
      <circle cx="230" cy="70" r="80" fill="#2f6fb51a" />
      <rect x="50" y="70" width="190" height="170" rx="24" fill="#fff" stroke="#2f6fb5" strokeWidth="4" />
      <path d="M50 94a24 24 0 0 1 24-24h142a24 24 0 0 1 24 24v18H50z" fill="#2f6fb5" />
      <rect x="88" y="52" width="10" height="34" rx="5" fill="#1f2430" />
      <rect x="192" y="52" width="10" height="34" rx="5" fill="#1f2430" />
      {[0, 1, 2, 3].map((row) =>
        [0, 1, 2, 3, 4].map((col) => (
          <rect key={`${row}-${col}`} x={72 + col * 32} y={128 + row * 26} width="20" height="14" rx="4" fill={row === 1 && col === 3 ? '#d62839' : '#e3eefc'} />
        )),
      )}
      <circle cx="232" cy="226" r="40" fill="#d62839" />
      <path d="M214 226l12 12 22-24" stroke="#fff" strokeWidth="8" fill="none" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}

export function PulseIllustration({ className = 'h-full w-full' }) {
  return (
    <svg viewBox="0 0 300 300" className={className} aria-hidden="true">
      <circle cx="150" cy="140" r="110" fill="#2a9d8f1a" />
      <path
        d="M150 236s-84-50-98-104c-10-40 18-74 54-74 20 0 34 10 44 26 10-16 24-26 44-26 36 0 64 34 54 74-14 54-98 104-98 104z"
        fill="#fff"
        stroke="#2a9d8f"
        strokeWidth="5"
      />
      <path d="M48 148h62l14-30 22 58 18-44 12 16h76" stroke="#d62839" strokeWidth="7" fill="none" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}
