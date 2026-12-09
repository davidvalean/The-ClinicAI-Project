import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { api, errorMessage } from '../api/client'
import DoctorAvatar from '../components/DoctorAvatar'
import Icon from '../components/Icon'
import { Alert, Button, ButtonLink, Card, EmptyState, LoadingBlock, PageHeader, Spinner } from '../components/ui'
import { dateParts, dayOfWeekName, formatLongDate, formatTime, nextDays, shortTime, toIsoDate } from '../utils/dates'
import { specialtyLabel } from '../utils/specialties'

// Owner: David (A). Date, free slots and confirmation for one doctor (GET /api/doctors/{id}/slots, POST /api/appointments).

const DAYS_AHEAD = 14
const REASON_MAX = 500

// The patient gets a clear explanation of what to do next instead of the raw backend message.
function bookingErrorMessage(error) {
  const status = error.response?.status
  const message = error.response?.data?.message ?? ''
  if (status === 409 && message.includes('already have')) {
    return 'You already have an appointment with this doctor on the chosen day. Pick another day.'
  }
  // AppointmentService: at most 3 scheduled appointments with the same doctor in any 7 consecutive days.
  if (status === 409 && message.includes('7 consecutive days')) {
    return 'You can have at most 3 appointments with the same doctor in any 7 days. Pick a later date or cancel another appointment.'
  }
  if (status === 409) return 'The chosen time has just been taken by someone else. Pick another time.'
  if (status === 400) return 'The chosen time is no longer available. Pick another time.'
  return errorMessage(error)
}

function StepTitle({ number, children }) {
  return (
    <h2 className="mb-4 flex items-center gap-3 text-lg font-semibold">
      <span className="grid h-8 w-8 place-items-center rounded-full bg-brand-50 text-sm text-brand-700">{number}</span>
      {children}
    </h2>
  )
}

function DayChip({ date, selected, closed, onSelect }) {
  const { weekday, day, month } = dateParts(date)
  const styles = selected
    ? 'bg-brand-600 text-white shadow-md ring-brand-600'
    : closed
      ? 'cursor-not-allowed bg-gray-50 text-muted/60 ring-black/5'
      : 'bg-white text-ink ring-black/10 hover:ring-brand-300 hover:bg-brand-50'
  return (
    <button
      type="button"
      onClick={onSelect}
      disabled={closed}
      aria-pressed={selected}
      className={`flex w-[4.5rem] shrink-0 snap-start flex-col items-center rounded-2xl px-2 py-3 ring-1 transition ${styles}`}
    >
      <span className="text-xs font-medium capitalize">{weekday}</span>
      <span className="font-display text-2xl leading-tight">{day}</span>
      <span className="text-xs capitalize">{closed ? 'closed' : month}</span>
    </button>
  )
}

function SlotGroup({ title, slots, selected, onSelect }) {
  if (slots.length === 0) return null
  return (
    <div>
      <p className="mb-2 text-sm font-medium text-muted">{title}</p>
      <div className="grid grid-cols-3 gap-2 sm:grid-cols-4 md:grid-cols-6">
        {slots.map((slot) => {
          const isSelected = slot.startTime === selected
          return (
            <button
              key={slot.startTime}
              type="button"
              onClick={() => onSelect(slot.startTime)}
              aria-pressed={isSelected}
              className={`rounded-full py-2.5 text-sm font-semibold ring-1 transition ${
                isSelected ? 'bg-brand-600 text-white ring-brand-600' : 'bg-white ring-black/10 hover:bg-brand-50 hover:ring-brand-300'
              }`}
            >
              {formatTime(slot.startTime)}
            </button>
          )
        })}
      </div>
    </div>
  )
}

export default function BookingPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const days = useMemo(() => nextDays(DAYS_AHEAD), [])

  // Doctor and slots are stored together with the request they answer, so a stale answer is never shown.
  const [doctorState, setDoctorState] = useState({ id: null, doctor: null, error: null })
  const [slotsState, setSlotsState] = useState({ key: null, slots: [], error: null })
  const [chosenDate, setChosenDate] = useState(null)
  const [selectedSlot, setSelectedSlot] = useState(null)
  const [reason, setReason] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [submitError, setSubmitError] = useState('')
  const [reloadCount, setReloadCount] = useState(0)

  useEffect(() => {
    let cancelled = false
    api
      .get(`/doctors/${id}`)
      .then(({ data }) => !cancelled && setDoctorState({ id, doctor: data, error: null }))
      .catch((error) => !cancelled && setDoctorState({ id, doctor: null, error }))
    return () => {
      cancelled = true
    }
  }, [id])

  const doctor = doctorState.id === id ? doctorState.doctor : null
  const doctorLoading = doctorState.id !== id
  const schedule = doctor?.schedule ?? []
  const workingDays = new Set(schedule.map((entry) => entry.dayOfWeek))
  const isClosed = (date) => !workingDays.has(dayOfWeekName(date))

  // Until the patient picks a day, show the first day the doctor works.
  const firstOpenDay = days.find((date) => !isClosed(date))
  const activeDate = chosenDate ?? (firstOpenDay ? toIsoDate(firstOpenDay) : null)
  const slotsKey = doctor && activeDate ? `${id}|${activeDate}|${reloadCount}` : null

  useEffect(() => {
    if (!slotsKey) return undefined
    let cancelled = false
    const [doctorId, date] = slotsKey.split('|')
    api
      .get(`/doctors/${doctorId}/slots`, { params: { date } })
      .then(({ data }) => !cancelled && setSlotsState({ key: slotsKey, slots: data, error: null }))
      .catch((error) => !cancelled && setSlotsState({ key: slotsKey, slots: [], error: errorMessage(error) }))
    return () => {
      cancelled = true
    }
  }, [slotsKey])

  const slotsLoading = slotsKey !== null && slotsState.key !== slotsKey
  const slots = slotsLoading ? [] : slotsState.slots
  const morning = slots.filter((slot) => new Date(slot.startTime).getHours() < 12)
  const afternoon = slots.filter((slot) => new Date(slot.startTime).getHours() >= 12)
  const activeSchedule = activeDate && schedule.find((entry) => entry.dayOfWeek === dayOfWeekName(new Date(`${activeDate}T00:00:00`)))

  function chooseDate(date) {
    setChosenDate(toIsoDate(date))
    setSelectedSlot(null)
    setSubmitError('')
  }

  function chooseSlot(startTime) {
    setSelectedSlot(startTime)
    setSubmitError('')
  }

  async function confirm() {
    if (!selectedSlot) return
    setSubmitting(true)
    setSubmitError('')
    try {
      const { data } = await api.post('/appointments', {
        doctorId: doctor.id,
        startTime: selectedSlot,
        reason: reason.trim() || null,
      })
      navigate('/programarile-mele', { state: { bookedId: data.id } })
    } catch (error) {
      setSubmitError(bookingErrorMessage(error))
      setSelectedSlot(null)
      // Someone may have taken the slot in the meantime: load the free slots again.
      setReloadCount((count) => count + 1)
      setSubmitting(false)
    }
  }

  if (doctorLoading) return <LoadingBlock text="Loading the doctor..." />

  if (!doctor) {
    const notFound = doctorState.error?.response?.status === 404
    return (
      <EmptyState
        icon={notFound ? 'stethoscope' : 'alert'}
        title={notFound ? 'Doctor not found' : 'Could not load the doctor'}
        action={<ButtonLink to="/medici">See all doctors</ButtonLink>}
      >
        {notFound ? 'It may have been removed or the link is wrong.' : errorMessage(doctorState.error)}
      </EmptyState>
    )
  }

  const doctorName = `Dr. ${doctor.firstName} ${doctor.lastName}`

  return (
    <div className="pb-10">
      <Link to={`/medici/${doctor.id}`} className="mb-6 inline-flex items-center gap-1 text-sm font-semibold text-muted hover:text-brand-600">
        <Icon name="arrow" className="h-4 w-4 rotate-180" /> Back to the doctor profile
      </Link>
      <PageHeader eyebrow="Online booking" title="Choose the day and time">
        The appointment lasts 30 minutes. You can cancel it from your account at least 24 hours before.
      </PageHeader>

      <div className="grid items-start gap-6 lg:grid-cols-[1fr_22rem]">
        <div className="min-w-0 space-y-6">
          <Card className="sm:p-8">
            <StepTitle number="1">Day</StepTitle>
            <div className="-mx-2 flex snap-x gap-2 overflow-x-auto px-2 pb-2 [scrollbar-width:thin]">
              {days.map((date) => (
                <DayChip
                  key={toIsoDate(date)}
                  date={date}
                  closed={isClosed(date)}
                  selected={toIsoDate(date) === activeDate}
                  onSelect={() => chooseDate(date)}
                />
              ))}
            </div>
            {!firstOpenDay && <p className="mt-3 text-sm text-muted">The doctor has no working hours in the next {DAYS_AHEAD} days.</p>}
          </Card>

          <Card className="sm:p-8">
            <StepTitle number="2">Time</StepTitle>
            {activeDate && (
              <p className="mb-5 text-sm text-muted">
                <span className="inline-block font-medium text-ink first-letter:uppercase">{formatLongDate(`${activeDate}T00:00:00`)}</span>
                {activeSchedule && ` · hours ${shortTime(activeSchedule.startTime)} - ${shortTime(activeSchedule.endTime)}`}
              </p>
            )}
            {slotsLoading ? (
              <div className="flex justify-center py-8">
                <Spinner />
              </div>
            ) : slotsState.error ? (
              <Alert>{slotsState.error}</Alert>
            ) : slots.length === 0 ? (
              <div className="rounded-2xl bg-canvas px-5 py-6 text-center text-sm text-muted">
                There are no free times left on this day. Pick another day above.
              </div>
            ) : (
              <div className="space-y-5">
                <SlotGroup title="Morning" slots={morning} selected={selectedSlot} onSelect={chooseSlot} />
                <SlotGroup title="Afternoon" slots={afternoon} selected={selectedSlot} onSelect={chooseSlot} />
              </div>
            )}
          </Card>

          <Card className="sm:p-8">
            <StepTitle number="3">Reason for the visit (optional)</StepTitle>
            <label htmlFor="reason" className="sr-only">
              Reason for the visit
            </label>
            <textarea
              id="reason"
              rows={4}
              maxLength={REASON_MAX}
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              placeholder="For example: yearly check-up, headaches for a few days..."
              className="w-full resize-y rounded-2xl border-0 bg-canvas px-4 py-3 text-ink ring-1 ring-black/10 outline-none placeholder:text-muted/70 focus:bg-white focus:ring-2 focus:ring-brand-500"
            />
            <p className="mt-1 text-right text-xs text-muted">
              {reason.length}/{REASON_MAX}
            </p>
          </Card>
        </div>

        {/* summary, stays in view while scrolling on large screens */}
        <Card className="space-y-5 lg:sticky lg:top-6">
          <div className="flex items-center gap-4">
            <DoctorAvatar seed={doctor.id} gender={doctor.gender} age={doctor.age} firstName={doctor.firstName} className="h-16 w-16" title={doctorName} />
            <div>
              <p className="font-semibold">{doctorName}</p>
              <p className="text-sm text-muted">{specialtyLabel(doctor.specialtyName)}</p>
            </div>
          </div>

          <dl className="space-y-3 rounded-2xl bg-canvas p-4 text-sm">
            <div className="flex items-center gap-3">
              <Icon name="calendar" className="h-5 w-5 text-brand-600" />
              <dt className="sr-only">Date</dt>
              <dd className="first-letter:uppercase">{activeDate ? formatLongDate(`${activeDate}T00:00:00`) : 'Choose a day'}</dd>
            </div>
            <div className="flex items-center gap-3">
              <Icon name="clock" className="h-5 w-5 text-brand-600" />
              <dt className="sr-only">Time</dt>
              <dd className={selectedSlot ? 'font-semibold' : 'text-muted'}>
                {selectedSlot ? `${formatTime(selectedSlot)} (30 minutes)` : 'Choose a time'}
              </dd>
            </div>
            <div className="flex items-center gap-3">
              <Icon name="pin" className="h-5 w-5 text-brand-600" />
              <dt className="sr-only">Location</dt>
              <dd>ClinicAI Clinic</dd>
            </div>
          </dl>

          {submitError && <Alert>{submitError}</Alert>}

          <Button className="w-full py-3.5 text-base" onClick={confirm} disabled={!selectedSlot} loading={submitting}>
            <Icon name="check" className="h-5 w-5" /> Confirm appointment
          </Button>
          <p className="text-center text-xs text-muted">The appointment shows up right away in your account, under "My appointments".</p>
        </Card>
      </div>
    </div>
  )
}
