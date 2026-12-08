// The backend stores specialty names in English; the interface shows them with these short labels.
const LABELS = {
  Cardiology: 'Cardiology',
  Dermatology: 'Dermatology',
  'Internal Medicine': 'Internal Medicine',
  Neurology: 'Neurology',
  Ophthalmology: 'Ophthalmology',
  Orthopedics: 'Orthopedics',
  'Otolaryngology (ENT)': 'ENT',
  Pediatrics: 'Pediatrics',
}

export function specialtyLabel(name) {
  return LABELS[name] ?? name
}
