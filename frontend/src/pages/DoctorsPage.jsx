import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { api, errorMessage } from '../api/client'
import DoctorAvatar from '../components/DoctorAvatar'
import Icon from '../components/Icon'
import RatingStars from '../components/RatingStars'
import { Alert, Button, ButtonLink, EmptyState, LoadingBlock, PageHeader } from '../components/ui'
import { specialtyLabel } from '../utils/specialties'

// Owner: Stefan (B). Doctors list (GET /api/doctors?specialtyId=) with a specialty filter and a name search.
// Each card shows the rating (averageRating, reviewCount); the list keeps the order sent by the backend.
// The selected specialty lives in the URL (?specialitate=3), so links from other pages open it filtered.

function FilterChip({ active, onClick, children }) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-pressed={active}
      className={`shrink-0 rounded-full px-4 py-2 text-sm font-semibold ring-1 transition ${
        active ? 'bg-brand-600 text-white ring-brand-600' : 'bg-white text-ink ring-black/10 hover:bg-brand-50 hover:ring-brand-300'
      }`}
    >
      {children}
    </button>
  )
}

function DoctorCard({ doctor }) {
  const name = `Dr. ${doctor.firstName} ${doctor.lastName}`
  return (
    <li className="flex flex-col overflow-hidden rounded-3xl bg-white shadow-sm ring-1 ring-black/5 transition hover:shadow-md">
      <Link to={`/medici/${doctor.id}`} className="group block">
        <DoctorAvatar seed={doctor.id} gender={doctor.gender} age={doctor.age} firstName={doctor.firstName} className="aspect-[4/3] w-full" rounded="" cover title={name} />
        <div className="px-5 pt-5">
          <h2 className="text-lg font-semibold group-hover:text-brand-600">{name}</h2>
          <p className="text-sm font-medium text-brand-600">{specialtyLabel(doctor.specialtyName)}</p>
          <RatingStars averageRating={doctor.averageRating} reviewCount={doctor.reviewCount} className="mt-1.5" />
        </div>
      </Link>
      <p className="line-clamp-3 flex-1 px-5 pt-2 text-sm text-muted">{doctor.bio || 'No description yet.'}</p>
      <div className="flex gap-2 p-5">
        <ButtonLink to={`/medici/${doctor.id}/programare`} className="flex-1">
          <Icon name="calendar" className="h-4 w-4" /> Book
        </ButtonLink>
        <ButtonLink to={`/medici/${doctor.id}`} variant="secondary" className="flex-1">
          Profile
        </ButtonLink>
      </div>
    </li>
  )
}

export default function DoctorsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const selectedId = searchParams.get('specialitate')
  const [specialties, setSpecialties] = useState([])
  // The doctors are stored together with the filter they answer, so a stale answer is never shown.
  const [doctorsState, setDoctorsState] = useState({ key: undefined, doctors: [], error: '' })
  const [search, setSearch] = useState('')

  useEffect(() => {
    api
      .get('/specialties')
      .then(({ data }) => setSpecialties(data))
      .catch(() => {
        // Without specialties the list still works, only the filter chips are missing.
      })
  }, [])

  useEffect(() => {
    let cancelled = false
    api
      .get('/doctors', { params: selectedId ? { specialtyId: selectedId } : {} })
      .then(({ data }) => !cancelled && setDoctorsState({ key: selectedId, doctors: data, error: '' }))
      .catch((error) => !cancelled && setDoctorsState({ key: selectedId, doctors: [], error: errorMessage(error, 'Could not load the doctors.') }))
    return () => {
      cancelled = true
    }
  }, [selectedId])

  const loading = doctorsState.key !== selectedId
  const term = search.trim().toLowerCase()
  const shown = loading
    ? []
    : doctorsState.doctors.filter((doctor) => `${doctor.firstName} ${doctor.lastName}`.toLowerCase().includes(term))
  const selectedSpecialty = specialties.find((specialty) => String(specialty.id) === selectedId)

  function selectSpecialty(id) {
    setSearchParams(id ? { specialitate: String(id) } : {}, { replace: true })
  }

  return (
    <div className="pb-10">
      <PageHeader eyebrow="Book online" title={selectedSpecialty ? `${specialtyLabel(selectedSpecialty.name)} doctors` : 'Our doctors'}>
        Pick a doctor to see their profile and weekly hours, or book a free time right away.
      </PageHeader>

      <div className="mb-8 space-y-4">
        <div className="relative max-w-md">
          <Icon name="user" className="pointer-events-none absolute inset-y-0 left-4 my-auto h-5 w-5 text-muted" />
          <label htmlFor="doctor-search" className="sr-only">
            Search by name
          </label>
          <input
            id="doctor-search"
            type="search"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            placeholder="Search by name..."
            className="w-full rounded-full border border-black/10 bg-white py-3 pr-4 pl-11 text-[15px] outline-none focus:border-brand-400 focus:ring-4 focus:ring-brand-50"
          />
        </div>
        {specialties.length > 0 && (
          <div className="-mx-3 flex gap-2 overflow-x-auto px-3 pb-1 sm:mx-0 sm:flex-wrap sm:px-0" role="group" aria-label="Filter by specialty">
            <FilterChip active={!selectedId} onClick={() => selectSpecialty(null)}>
              All
            </FilterChip>
            {specialties.map((specialty) => (
              <FilterChip key={specialty.id} active={String(specialty.id) === selectedId} onClick={() => selectSpecialty(specialty.id)}>
                {specialtyLabel(specialty.name)}
              </FilterChip>
            ))}
          </div>
        )}
      </div>

      {loading ? (
        <LoadingBlock text="Loading the doctors..." />
      ) : doctorsState.error ? (
        <Alert>{doctorsState.error}</Alert>
      ) : shown.length === 0 ? (
        <EmptyState
          icon="stethoscope"
          title="No doctors found"
          action={
            (term || selectedId) && (
              <Button
                variant="secondary"
                onClick={() => {
                  setSearch('')
                  selectSpecialty(null)
                }}
              >
                Show all doctors
              </Button>
            )
          }
        >
          {term ? 'No doctor matches your search.' : 'There are no doctors in this specialty yet.'}
        </EmptyState>
      ) : (
        <>
          <p className="mb-4 text-sm text-muted">
            {shown.length} {shown.length === 1 ? 'doctor' : 'doctors'}
          </p>
          <ul className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
            {shown.map((doctor) => (
              <DoctorCard key={doctor.id} doctor={doctor} />
            ))}
          </ul>
        </>
      )}
    </div>
  )
}
