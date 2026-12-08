import { useCallback, useEffect, useMemo, useState } from 'react'
import { api, errorMessage } from '../api/client'
import Icon from '../components/Icon'
import { AiConversationModal, AiSummaryModal } from '../components/PatientAiPanels'
import { Alert, Button, ButtonLink, Card, EmptyState, LoadingBlock, PageHeader } from '../components/ui'
import { useAuth } from '../context/auth'
import { dateParts, formatLongDate, formatTime, hoursUntil, toIsoDate } from '../utils/dates'

// Owner: Stefan (B). The logged-in doctor's appointments, one week at a time
// (GET /api/appointments/doctor?from=&to=), with "mark completed" (PATCH .../complete)
// and "cancel" (PATCH .../cancel, only before the appointment starts). Every appointment that is not
// cancelled also opens the patient's AI conversation (read only) and an AI summary of it.

const STATUS = {
  SCHEDULED: { label: 'Scheduled', style: 'bg-emerald-50 text-emerald-700 ring-emerald-200' },
  COMPLETED: { label: 'Completed', style: 'bg-sky-50 text-sky-700 ring-sky-200' },
  CANCELLED: { label: 'Cancelled', style: 'bg-brand-50 text-brand-700 ring-brand-200' },
}

// Monday of the week that contains the given day, at midnight.
function mondayOf(date) {
  const day = new Date(date.getFullYear(), date.getMonth(), date.getDate())
  day.setDate(day.getDate() - ((day.getDay() + 6) % 7))
  return day
}

function addDays(date, count) {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate() + count)
}

function AppointmentRow({ appointment, onUpdated }) {
  const [busy, setBusy] = useState(null)
  const [confirmingCancel, setConfirmingCancel] = useState(false)
  const [error, setError] = useState('')
  // Which AI dialog is open ('chat' or 'summary'); the last summary is kept so reopening is instant.
  const [aiView, setAiView] = useState(null)
  const [aiSummary, setAiSummary] = useState(null)
  const closeAiView = useCallback(() => setAiView(null), [])

  const started = hoursUntil(appointment.startTime) <= 0
  const scheduled = appointment.status === 'SCHEDULED'
  const cancelled = appointment.status === 'CANCELLED'
  const status = STATUS[appointment.status] ?? STATUS.SCHEDULED

  async function run(action) {
    setBusy(action)
    setError('')
    try {
      const { data } = await api.patch(`/appointments/${appointment.id}/${action}`)
      onUpdated(data)
    } catch (actionError) {
      setError(errorMessage(actionError))
    } finally {
      setBusy(null)
      setConfirmingCancel(false)
    }
  }

  return (
    <li className={`rounded-3xl bg-white p-5 shadow-sm ring-1 ring-black/5 sm:p-6 ${cancelled ? 'opacity-70' : ''}`}>
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center">
        <div className="flex w-24 shrink-0 flex-col items-center rounded-2xl bg-canvas py-2">
          <span className="font-display text-2xl leading-tight">{formatTime(appointment.startTime)}</span>
          <span className="text-xs text-muted">to {formatTime(appointment.endTime)}</span>
        </div>

        <div className="min-w-0 flex-1">
          <div className="mb-1 flex flex-wrap items-center gap-2">
            <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ring-1 ${status.style}`}>{status.label}</span>
            {scheduled && started && <span className="text-xs font-medium text-amber-700">Waiting to be marked completed</span>}
          </div>
          <p className="flex items-center gap-2 font-semibold">
            <Icon name="user" className="h-4 w-4 text-muted" />
            {appointment.patientFirstName} {appointment.patientLastName}
          </p>
          <p className="mt-2 rounded-xl bg-canvas px-3 py-2 text-sm text-muted">
            {appointment.reason ? `"${appointment.reason}"` : 'No reason given.'}
          </p>
          {!cancelled && (
            <div className="mt-3 flex flex-wrap gap-2">
              <Button variant="secondary" className="!px-4 !py-2" onClick={() => setAiView('chat')}>
                <Icon name="chat" className="h-4 w-4" /> AI conversation
              </Button>
              <Button variant="secondary" className="!px-4 !py-2" onClick={() => setAiView('summary')}>
                <Icon name="sparkle" className="h-4 w-4" /> AI summary
              </Button>
            </div>
          )}
        </div>

        {scheduled && (
          <div className="flex shrink-0 flex-col items-stretch gap-2 sm:w-44">
            {confirmingCancel ? (
              <>
                <p className="text-center text-sm font-medium">Cancel this appointment?</p>
                <Button variant="danger" onClick={() => run('cancel')} loading={busy === 'cancel'}>
                  Yes, cancel
                </Button>
                <Button variant="ghost" onClick={() => setConfirmingCancel(false)} disabled={busy !== null}>
                  No, keep it
                </Button>
              </>
            ) : started ? (
              <Button onClick={() => run('complete')} loading={busy === 'complete'}>
                <Icon name="check" className="h-4 w-4" /> Mark completed
              </Button>
            ) : (
              <Button variant="danger" onClick={() => setConfirmingCancel(true)}>
                <Icon name="close" className="h-4 w-4" /> Cancel
              </Button>
            )}
          </div>
        )}
      </div>
      {error && (
        <div className="mt-4">
          <Alert>{error}</Alert>
        </div>
      )}
      {!cancelled && aiView === 'chat' && <AiConversationModal appointment={appointment} onClose={closeAiView} />}
      {!cancelled && aiView === 'summary' && (
        <AiSummaryModal appointment={appointment} summary={aiSummary} onSummary={setAiSummary} onClose={closeAiView} />
      )}
    </li>
  )
}

export default function DoctorPanelPage() {
  const { user } = useAuth()
  const [todayIso] = useState(() => toIsoDate(new Date()))
  const [weekStart, setWeekStart] = useState(() => mondayOf(new Date()))
  const [selectedDate, setSelectedDate] = useState(todayIso)
  // The appointments are stored together with the week they belong to, so a stale answer is never shown.
  const [weekState, setWeekState] = useState({ key: null, appointments: [], error: '' })

  const days = useMemo(() => Array.from({ length: 7 }, (_, index) => addDays(weekStart, index)), [weekStart])
  const weekKey = toIsoDate(weekStart)

  useEffect(() => {
    let cancelled = false
    const from = toIsoDate(days[0])
    const to = toIsoDate(days[6])
    api
      .get('/appointments/doctor', { params: { from, to } })
      .then(({ data }) => !cancelled && setWeekState({ key: from, appointments: data, error: '' }))
      .catch((error) => !cancelled && setWeekState({ key: from, appointments: [], error: errorMessage(error, 'Could not load your appointments.') }))
    return () => {
      cancelled = true
    }
  }, [days])

  const loading = weekState.key !== weekKey
  const appointments = loading ? [] : weekState.appointments
  const ofDay = (iso) => appointments.filter((appointment) => appointment.startTime.slice(0, 10) === iso)
  const dayAppointments = ofDay(selectedDate)
  const activeCount = (iso) => ofDay(iso).filter((appointment) => appointment.status !== 'CANCELLED').length

  const weekTotals = {
    scheduled: appointments.filter((appointment) => appointment.status === 'SCHEDULED').length,
    completed: appointments.filter((appointment) => appointment.status === 'COMPLETED').length,
    cancelled: appointments.filter((appointment) => appointment.status === 'CANCELLED').length,
  }

  function moveWeek(offset) {
    const start = addDays(weekStart, offset * 7)
    setWeekStart(start)
    setSelectedDate(toIsoDate(start))
  }

  function goToToday() {
    setWeekStart(mondayOf(new Date()))
    setSelectedDate(todayIso)
  }

  function replaceAppointment(updated) {
    setWeekState((current) => ({
      ...current,
      appointments: current.appointments.map((appointment) => (appointment.id === updated.id ? { ...appointment, ...updated } : appointment)),
    }))
  }

  const weekLabel = `${dateParts(days[0]).day} ${dateParts(days[0]).month} - ${dateParts(days[6]).day} ${dateParts(days[6]).month} ${days[6].getFullYear()}`

  return (
    <div className="pb-10">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
        <PageHeader eyebrow={`Hi, Dr. ${user?.lastName ?? ''}`} title="Doctor panel">
          Your appointments for the week. Mark them completed after the visit, or cancel them before they start.
        </PageHeader>
        {user?.doctorId && (
          <ButtonLink to={`/medici/${user.doctorId}`} variant="secondary" className="shrink-0">
            <Icon name="user" className="h-4 w-4" /> My public profile
          </ButtonLink>
        )}
      </div>

      <div className="mb-6 grid grid-cols-3 gap-3 sm:max-w-xl">
        {[
          ['Scheduled', weekTotals.scheduled],
          ['Completed', weekTotals.completed],
          ['Cancelled', weekTotals.cancelled],
        ].map(([label, value]) => (
          <div key={label} className="rounded-2xl bg-white px-4 py-3 shadow-sm ring-1 ring-black/5">
            <p className="font-display text-2xl">{loading ? '-' : value}</p>
            <p className="text-xs text-muted">{label} this week</p>
          </div>
        ))}
      </div>

      <Card className="mb-6 sm:p-6">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <p className="font-semibold">{weekLabel}</p>
          <div className="flex items-center gap-1">
            <Button variant="ghost" className="!px-3" onClick={() => moveWeek(-1)} aria-label="Previous week">
              <Icon name="arrow" className="h-4 w-4 rotate-180" />
            </Button>
            <Button variant="secondary" className="!py-2" onClick={goToToday}>
              Today
            </Button>
            <Button variant="ghost" className="!px-3" onClick={() => moveWeek(1)} aria-label="Next week">
              <Icon name="arrow" className="h-4 w-4" />
            </Button>
          </div>
        </div>
        <div className="-mx-2 flex gap-2 overflow-x-auto px-2 pb-1 sm:grid sm:grid-cols-7">
          {days.map((date) => {
            const iso = toIsoDate(date)
            const { weekday, day } = dateParts(date)
            const selected = iso === selectedDate
            const count = loading ? null : activeCount(iso)
            return (
              <button
                key={iso}
                type="button"
                onClick={() => setSelectedDate(iso)}
                aria-pressed={selected}
                className={`flex w-[4.5rem] shrink-0 flex-col items-center rounded-2xl px-2 py-3 ring-1 transition sm:w-auto ${
                  selected ? 'bg-brand-600 text-white ring-brand-600' : 'bg-white ring-black/10 hover:bg-brand-50 hover:ring-brand-300'
                }`}
              >
                <span className="text-xs font-medium capitalize">{weekday}</span>
                <span className="font-display text-2xl leading-tight">{day}</span>
                <span className={`text-xs ${selected ? 'text-white/85' : iso === todayIso ? 'font-semibold text-brand-600' : 'text-muted'}`}>
                  {count === null ? ' ' : iso === todayIso && !selected ? 'today' : `${count} appt.`}
                </span>
              </button>
            )
          })}
        </div>
      </Card>

      <h2 className="mb-4 text-lg font-semibold first-letter:uppercase">{formatLongDate(`${selectedDate}T00:00:00`)}</h2>

      {loading ? (
        <LoadingBlock text="Loading your appointments..." />
      ) : weekState.error ? (
        <Alert>{weekState.error}</Alert>
      ) : dayAppointments.length === 0 ? (
        <EmptyState icon="calendar" title="No appointments on this day">
          Pick another day of the week, or move to the next week.
        </EmptyState>
      ) : (
        <ul className="space-y-4">
          {dayAppointments.map((appointment) => (
            <AppointmentRow key={appointment.id} appointment={appointment} onUpdated={replaceAppointment} />
          ))}
        </ul>
      )}
    </div>
  )
}
