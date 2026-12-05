// The backend stores specialty names in English; the interface shows them in Romanian.
const ROMANIAN_NAMES = {
  Cardiology: 'Cardiologie',
  Dermatology: 'Dermatologie',
  'Internal Medicine': 'Medicină internă',
  Neurology: 'Neurologie',
  Ophthalmology: 'Oftalmologie',
  Orthopedics: 'Ortopedie',
  'Otolaryngology (ENT)': 'ORL',
  Pediatrics: 'Pediatrie',
}

export function specialtyLabel(name) {
  return ROMANIAN_NAMES[name] ?? name
}
