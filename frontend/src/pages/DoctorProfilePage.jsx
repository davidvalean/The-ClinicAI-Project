import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { api, errorMessage } from '../api/client'
import DoctorAvatar from '../components/DoctorAvatar'
import DoctorReviews from '../components/DoctorReviews'
import Icon from '../components/Icon'
import RatingStars from '../components/RatingStars'
import { ButtonLink, Card, EmptyState, LoadingBlock } from '../components/ui'
import { useAuth } from '../context/auth'
import { shortTime } from '../utils/dates'
import { formatRating } from '../utils/ratings'
import { specialtyLabel } from '../utils/specialties'

// Owner: Stefan (B). Public profile of one doctor with the weekly schedule (GET /api/doctors/{id}),
// the average rating and the reviews (GET /api/doctors/{id}/reviews, see DoctorReviews).

const WEEK = [
  ['MONDAY', 'Monday'],
  ['TUESDAY', 'Tuesday'],
  ['WEDNESDAY', 'Wednesday'],
  ['THURSDAY', 'Thursday'],
  ['FRIDAY', 'Friday'],
  ['SATURDAY', 'Saturday'],
  ['SUNDAY', 'Sunday'],
]

const TODAY = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'][new Date().getDay()]

// Who may book: patients go to the booking page, visitors are sent to log in first
// (the booking route is protected), doctors and admins cannot book.
function BookingAction({ doctorId }) {
  const { user } = useAuth()
  if (user && user.role !== 'PATIENT') {
    return <p className="rounded-2xl bg-canvas px-4 py-3 text-center text-sm text-muted">Only patient accounts can book appointments.</p>
  }
  return (
    <ButtonLink to={`/medici/${doctorId}/programare`} className="w-full py-3.5 text-base">
      <Icon name="calendar" className="h-5 w-5" /> {user ? 'Book an appointment' : 'Sign in to book'}
    </ButtonLink>
  )
}

export default function DoctorProfilePage() {
  const { id } = useParams()
  const [state, setState] = useState({ id: null, doctor: null, error: null })

  useEffect(() => {
    let cancelled = false
    api
      .get(`/doctors/${id}`)
      .then(({ data }) => !cancelled && setState({ id, doctor: data, error: null }))
      .catch((error) => !cancelled && setState({ id, doctor: null, error }))
    return () => {
      cancelled = true
    }
  }, [id])

  if (state.id !== id) return <LoadingBlock text="Loading the doctor..." />

  const doctor = state.doctor
  if (!doctor) {
    const notFound = state.error?.response?.status === 404
    return (
      <EmptyState
        icon={notFound ? 'stethoscope' : 'alert'}
        title={notFound ? 'Doctor not found' : 'Could not load the doctor'}
        action={<ButtonLink to="/medici">See all doctors</ButtonLink>}
      >
        {notFound ? 'It may have been removed or the link is wrong.' : errorMessage(state.error)}
      </EmptyState>
    )
  }

  const name = `Dr. ${doctor.firstName} ${doctor.lastName}`
  const hoursByDay = Object.fromEntries((doctor.schedule ?? []).map((entry) => [entry.dayOfWeek, entry]))
  const workingDays = WEEK.filter(([key]) => hoursByDay[key]).length

  return (
    <div className="pb-10">
      <Link to="/medici" className="mb-6 inline-flex items-center gap-1 text-sm font-semibold text-muted hover:text-brand-600">
        <Icon name="arrow" className="h-4 w-4 rotate-180" /> All doctors
      </Link>

      <div className="grid items-start gap-6 lg:grid-cols-[1fr_24rem]">
        <div className="min-w-0 space-y-6">
          <section className="overflow-hidden rounded-[2rem] bg-white shadow-sm ring-1 ring-black/5 sm:flex">
            <DoctorAvatar seed={doctor.id} gender={doctor.gender} age={doctor.age} firstName={doctor.firstName} className="aspect-square w-full sm:w-64" rounded="" cover title={name} />
            <div className="flex flex-col justify-center p-6 sm:p-10">
              <Link
                to={`/medici?specialitate=${doctor.specialtyId}`}
                className="mb-2 inline-flex w-fit rounded-full bg-brand-50 px-3 py-1 text-sm font-semibold text-brand-700 hover:bg-brand-100"
              >
                {specialtyLabel(doctor.specialtyName)}
              </Link>
              <h1 className="font-display text-3xl sm:text-4xl">{name}</h1>
              <a href="#recenzii" className="mt-3 w-fit rounded-lg hover:opacity-80">
                <RatingStars averageRating={doctor.averageRating} reviewCount={doctor.reviewCount} size="lg" />
              </a>
              <p className="mt-3 flex items-center gap-2 text-sm text-muted">
                <Icon name="clock" className="h-4 w-4" />
                {workingDays > 0 ? `Sees patients ${workingDays} ${workingDays === 1 ? 'day' : 'days'} a week` : 'No working hours set yet'}
              </p>
            </div>
          </section>

          <Card className="sm:p-8">
            <h2 className="mb-3 text-lg font-semibold">About</h2>
            <p className="leading-relaxed whitespace-pre-line text-muted">{doctor.bio || 'This doctor has not added a description yet.'}</p>
          </Card>

          <Card className="scroll-mt-6 sm:p-8">
            <section id="recenzii" aria-labelledby="recenzii-titlu">
              <div className="mb-5 flex flex-wrap items-end justify-between gap-3">
                <h2 id="recenzii-titlu" className="text-lg font-semibold">
                  Recenzii
                </h2>
                {doctor.averageRating != null && (
                  <p className="text-sm text-muted">
                    <span className="font-display text-3xl text-ink">{formatRating(doctor.averageRating)}</span> / 5 · {doctor.reviewCount} recenzii
                  </p>
                )}
              </div>
              {doctor.averageRating == null && doctor.reviewCount > 0 && (
                <p className="mb-4 rounded-2xl bg-canvas px-4 py-3 text-sm text-muted">Nota medie apare după cel puțin 3 recenzii.</p>
              )}
              <DoctorReviews doctorId={doctor.id} />
            </section>
          </Card>
        </div>

        <Card className="space-y-5 lg:sticky lg:top-6">
          <h2 className="flex items-center gap-2 text-lg font-semibold">
            <Icon name="calendar" className="h-5 w-5 text-brand-600" /> Weekly hours
          </h2>
          <ul className="divide-y divide-black/5 rounded-2xl bg-canvas px-4">
            {WEEK.map(([key, label]) => {
              const hours = hoursByDay[key]
              return (
                <li key={key} className={`flex items-center justify-between py-2.5 text-sm ${key === TODAY ? 'font-semibold' : ''}`}>
                  <span>
                    {label}
                    {key === TODAY && <span className="ml-2 rounded-full bg-brand-600 px-2 py-0.5 text-[11px] text-white">Today</span>}
                  </span>
                  <span className={hours ? 'text-ink' : 'text-muted'}>
                    {hours ? `${shortTime(hours.startTime)} - ${shortTime(hours.endTime)}` : 'Closed'}
                  </span>
                </li>
              )
            })}
          </ul>
          {workingDays > 0 ? (
            <BookingAction doctorId={doctor.id} />
          ) : (
            <p className="text-center text-sm text-muted">Booking opens once the doctor has working hours.</p>
          )}
          <p className="text-center text-xs text-muted">Appointments last 30 minutes.</p>
        </Card>
      </div>
    </div>
  )
}
