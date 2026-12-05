// Simple line icons, one per specialty; unknown specialties get the stethoscope.
const ICON_PATHS = {
  Cardiology: 'M12 21s-7-4.5-9.5-9A5.5 5.5 0 0 1 12 6a5.5 5.5 0 0 1 9.5 6c-2.5 4.5-9.5 9-9.5 9zM3 12h4l2-3 3 6 2-3h7',
  Dermatology: 'M12 3c3 4 6 7.5 6 11a6 6 0 0 1-12 0c0-3.5 3-7 6-11zM9.5 15a2.5 2.5 0 0 0 2.5 2.5',
  'Internal Medicine': 'M6 3v6a4 4 0 0 0 8 0V3M10 13v3a5 5 0 0 0 10 0v-2M20 12a2 2 0 1 1 0 .01',
  Neurology: 'M9 4a3 3 0 0 0-3 3 3 3 0 0 0-2 5 3 3 0 0 0 2 5 3 3 0 0 0 6 1V5a2 2 0 0 0-3-1zM15 4a3 3 0 0 1 3 3 3 3 0 0 1 2 5 3 3 0 0 1-2 5 3 3 0 0 1-6 1',
  Ophthalmology: 'M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z',
  Orthopedics: 'M7 4a2.5 2.5 0 0 0-2 4l11 11a2.5 2.5 0 1 0 4-3 2.5 2.5 0 1 0-3-4L8 3a2.5 2.5 0 0 0-1 1z',
  'Otolaryngology (ENT)': 'M8 18c0 2 1.5 3 3 3s3-1.5 3-3c0-3 4-4 4-9a6 6 0 0 0-12 0M10 9a2 2 0 0 1 4 0c0 2-2 2-2 4',
  Pediatrics: 'M12 4a3 3 0 1 1 0 6 3 3 0 0 1 0-6zM7 21v-5l-2-3 3-2h8l3 2-2 3v5M10 21v-4h4v4',
}

export default function SpecialtyIcon({ name, className = 'h-6 w-6' }) {
  return (
    <svg viewBox="0 0 24 24" className={className} fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d={ICON_PATHS[name] ?? ICON_PATHS['Internal Medicine']} />
    </svg>
  )
}
