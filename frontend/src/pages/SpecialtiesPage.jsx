import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api, errorMessage } from '../api/client'
import Icon from '../components/Icon'
import SpecialtyIcon from '../components/SpecialtyIcon'
import { Alert, ButtonLink, EmptyState, LoadingBlock, PageHeader } from '../components/ui'
import { specialtyLabel } from '../utils/specialties'

// Owner: Stefan (B). All specialties of the clinic (GET /api/specialties), each with its number of doctors.

export default function SpecialtiesPage() {
  const [state, setState] = useState({ loading: true, specialties: [], doctors: [], error: '' })

  useEffect(() => {
    let cancelled = false
    Promise.all([api.get('/specialties'), api.get('/doctors')])
      .then(([specialtiesResponse, doctorsResponse]) => {
        if (!cancelled) {
          setState({ loading: false, specialties: specialtiesResponse.data, doctors: doctorsResponse.data, error: '' })
        }
      })
      .catch((error) => {
        if (!cancelled) {
          setState({ loading: false, specialties: [], doctors: [], error: errorMessage(error, 'Could not load the specialties.') })
        }
      })
    return () => {
      cancelled = true
    }
  }, [])

  const doctorsPerSpecialty = state.doctors.reduce((counts, doctor) => {
    counts[doctor.specialtyId] = (counts[doctor.specialtyId] ?? 0) + 1
    return counts
  }, {})

  return (
    <div className="pb-10">
      <PageHeader eyebrow="Our clinic" title="Specialties">
        Choose a specialty to see its doctors. Not sure where to go? The AI assistant can point you to the right one.
      </PageHeader>

      {state.loading ? (
        <LoadingBlock text="Loading the specialties..." />
      ) : state.error ? (
        <Alert>{state.error}</Alert>
      ) : state.specialties.length === 0 ? (
        <EmptyState icon="stethoscope" title="No specialties yet">
          The clinic has not added any specialties yet.
        </EmptyState>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {state.specialties.map((specialty) => {
            const count = doctorsPerSpecialty[specialty.id] ?? 0
            return (
              <Link
                key={specialty.id}
                to={`/medici?specialitate=${specialty.id}`}
                className="group flex flex-col rounded-3xl bg-white p-7 shadow-sm ring-1 ring-black/5 transition hover:-translate-y-0.5 hover:shadow-md"
              >
                <span className="mb-5 grid h-14 w-14 place-items-center rounded-2xl bg-brand-50 text-brand-600 transition group-hover:bg-brand-600 group-hover:text-white">
                  <SpecialtyIcon name={specialty.name} className="h-7 w-7" />
                </span>
                <h2 className="text-xl font-semibold">{specialtyLabel(specialty.name)}</h2>
                {specialty.description && <p className="mt-2 flex-1 text-sm text-muted">{specialty.description}</p>}
                <p className="mt-5 flex items-center justify-between text-sm font-semibold">
                  <span className="text-muted">
                    {count} {count === 1 ? 'doctor' : 'doctors'}
                  </span>
                  <span className="flex items-center gap-1 text-brand-600">
                    See doctors <Icon name="arrow" className="h-4 w-4 transition group-hover:translate-x-0.5" />
                  </span>
                </p>
              </Link>
            )
          })}
        </div>
      )}

      <div className="mt-10 flex flex-col items-start gap-4 rounded-3xl bg-white p-6 shadow-sm ring-1 ring-black/5 sm:flex-row sm:items-center sm:justify-between sm:p-8">
        <div className="flex items-center gap-4">
          <span className="grid h-12 w-12 shrink-0 place-items-center rounded-2xl bg-brand-50 text-brand-600">
            <Icon name="sparkle" className="h-6 w-6" />
          </span>
          <p className="text-muted">
            <span className="block font-semibold text-ink">Not sure which specialty you need?</span>
            Describe your symptoms to the AI assistant and get a recommendation.
          </p>
        </div>
        <ButtonLink to="/asistent" className="shrink-0">
          Ask the assistant
        </ButtonLink>
      </div>
    </div>
  )
}
