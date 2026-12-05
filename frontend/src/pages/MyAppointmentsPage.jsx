import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { api, errorMessage } from '../api/client'
import DoctorAvatar from '../components/DoctorAvatar'
import Icon from '../components/Icon'
import { Alert, Button, ButtonLink, EmptyState, LoadingBlock, PageHeader } from '../components/ui'
import { useAuth } from '../context/auth'
import { dateParts, formatLongDate, formatTime, hoursUntil } from '../utils/dates'
import { specialtyLabel } from '../utils/specialties'

// Owner: David (A). GET /api/appointments/me and cancel (PATCH /api/appointments/{id}/cancel).

const CANCEL_NOTICE_HOURS = 24

const STATUS = {
  SCHEDULED: { label: 'Confirmată', style: 'bg-emerald-50 text-emerald-700 ring-emerald-200' },
  PAST: { label: 'Încheiată', style: 'bg-gray-100 text-muted ring-black/10' },
  COMPLETED: { label: 'Finalizată', style: 'bg-sky-50 text-sky-700 ring-sky-200' },
  CANCELLED: { label: 'Anulată', style: 'bg-brand-50 text-brand-700 ring-brand-200' },
}

function isUpcoming(appointment) {
  return appointment.status === 'SCHEDULED' && hoursUntil(appointment.startTime) > 0
}

function cancelErrorMessage(error) {
  if (error.response?.status === 409) {
    return 'Programarea nu mai poate fi anulată (se poate anula doar cu cel puțin 24 de ore înainte).'
  }
  return errorMessage(error, 'Nu am putut anula programarea. Încearcă din nou.')
}

function AppointmentCard({ appointment, highlighted, onCancelled }) {
  const [confirming, setConfirming] = useState(false)
  const [cancelling, setCancelling] = useState(false)
  const [error, setError] = useState('')

  const upcoming = isUpcoming(appointment)
  const canCancel = upcoming && hoursUntil(appointment.startTime) >= CANCEL_NOTICE_HOURS
  const statusKey = appointment.status === 'SCHEDULED' && !upcoming ? 'PAST' : appointment.status
  const status = STATUS[statusKey] ?? STATUS.PAST
  const { weekday, day, month } = dateParts(appointment.startTime)
  const doctorName = `Dr. ${appointment.doctorFirstName} ${appointment.doctorLastName}`

  async function cancel() {
    setCancelling(true)
    setError('')
    try {
      const { data } = await api.patch(`/appointments/${appointment.id}/cancel`)
      onCancelled(data)
    } catch (cancelError) {
      setError(cancelErrorMessage(cancelError))
      setCancelling(false)
      setConfirming(false)
    }
  }

  return (
    <li
      className={`rounded-3xl bg-white p-5 shadow-sm ring-1 transition sm:p-6 ${
        highlighted ? 'ring-2 ring-emerald-400' : 'ring-black/5'
      } ${appointment.status === 'CANCELLED' ? 'opacity-75' : ''}`}
    >
      <div className="flex flex-col gap-5 sm:flex-row sm:items-center">
        {/* calendar tile */}
        <div
          className={`flex w-20 shrink-0 flex-col items-center rounded-2xl py-2 ${upcoming ? 'bg-brand-600 text-white' : 'bg-canvas text-ink'}`}
        >
          <span className="text-xs font-medium capitalize opacity-80">{weekday}</span>
          <span className="font-display text-3xl leading-tight">{day}</span>
          <span className="text-xs capitalize opacity-80">{month}</span>
        </div>

        <div className="min-w-0 flex-1">
          <div className="mb-1 flex flex-wrap items-center gap-2">
            <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ring-1 ${status.style}`}>{status.label}</span>
            <span className="flex items-center gap-1 text-sm text-muted">
              <Icon name="clock" className="h-4 w-4" />
              {formatTime(appointment.startTime)} - {formatTime(appointment.endTime)}
            </span>
          </div>
          <div className="flex items-center gap-3">
            <DoctorAvatar seed={appointment.doctorId} firstName={appointment.doctorFirstName} className="h-10 w-10" title={doctorName} />
            <div className="min-w-0">
              <Link to={`/medici/${appointment.doctorId}`} className="font-semibold hover:text-brand-600">
                {doctorName}
              </Link>
              <p className="text-sm text-muted">{specialtyLabel(appointment.specialtyName)}</p>
            </div>
          </div>
          <p className="mt-2 text-sm text-muted first-letter:uppercase">{formatLongDate(appointment.startTime)}</p>
          {appointment.reason && <p className="mt-2 rounded-xl bg-canvas px-3 py-2 text-sm">„{appointment.reason}”</p>}
        </div>

        {upcoming && (
          <div className="flex shrink-0 flex-col items-stretch gap-2 sm:w-48">
            {confirming ? (
              <>
                <p className="text-center text-sm font-medium">Sigur anulezi?</p>
                <Button variant="danger" onClick={cancel} loading={cancelling}>
                  Da, anulează
                </Button>
                <Button variant="ghost" onClick={() => setConfirming(false)} disabled={cancelling}>
                  Nu, păstrează
                </Button>
              </>
            ) : canCancel ? (
              <Button variant="danger" onClick={() => setConfirming(true)}>
                <Icon name="close" className="h-4 w-4" /> Anulează
              </Button>
            ) : (
              <p className="rounded-2xl bg-canvas px-3 py-2 text-center text-xs text-muted">
                Mai sunt mai puțin de 24 de ore, programarea nu mai poate fi anulată online.
              </p>
            )}
          </div>
        )}
      </div>
      {error && (
        <div className="mt-4">
          <Alert>{error}</Alert>
        </div>
      )}
    </li>
  )
}

export default function MyAppointmentsPage() {
  const { user } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()

  // The booking page sends the new appointment's id, so we can say "done" and highlight it once.
  const [bookedId] = useState(() => location.state?.bookedId ?? null)
  const [appointments, setAppointments] = useState(null)
  const [loadError, setLoadError] = useState('')
  const [tab, setTab] = useState('upcoming')
  const [notice, setNotice] = useState(bookedId ? 'booked' : null)

  useEffect(() => {
    // Forget the "just booked" flag, so a page refresh does not show the message again.
    if (location.state?.bookedId) navigate(location.pathname, { replace: true, state: null })
  }, [location, navigate])

  useEffect(() => {
    let cancelled = false
    api
      .get('/appointments/me')
      .then(({ data }) => !cancelled && setAppointments(data))
      .catch((error) => !cancelled && setLoadError(errorMessage(error, 'Nu am putut încărca programările.')))
    return () => {
      cancelled = true
    }
  }, [])

  function replaceAppointment(updated) {
    setAppointments((current) => current.map((appointment) => (appointment.id === updated.id ? updated : appointment)))
    setNotice('cancelled')
  }

  const header = (
    <PageHeader eyebrow={`Bună, ${user?.firstName ?? ''}`} title="Programările mele">
      Aici vezi programările tale viitoare și istoricul. Poți anula o programare cu cel puțin 24 de ore înainte.
    </PageHeader>
  )

  if (loadError) {
    return (
      <div className="pb-10">
        {header}
        <Alert>{loadError}</Alert>
      </div>
    )
  }

  if (!appointments) {
    return (
      <div className="pb-10">
        {header}
        <LoadingBlock text="Se încarcă programările..." />
      </div>
    )
  }

  // The backend already sorts them: upcoming soonest first, then past ones most recent first.
  const upcoming = appointments.filter(isUpcoming)
  const history = appointments.filter((appointment) => !isUpcoming(appointment))
  const shown = tab === 'upcoming' ? upcoming : history

  const tabs = [
    { key: 'upcoming', label: 'Viitoare', count: upcoming.length },
    { key: 'history', label: 'Istoric', count: history.length },
  ]

  return (
    <div className="pb-10">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
        {header}
        <ButtonLink to="/medici" className="shrink-0">
          <Icon name="plus" className="h-4 w-4" /> Programare nouă
        </ButtonLink>
      </div>

      {notice === 'booked' && (
        <div className="mb-6">
          <Alert type="success">Programarea a fost confirmată. O găsești mai jos, marcată cu verde.</Alert>
        </div>
      )}
      {notice === 'cancelled' && (
        <div className="mb-6">
          <Alert type="info">Programarea a fost anulată, iar ora a devenit liberă pentru alți pacienți.</Alert>
        </div>
      )}

      <div className="mb-6 inline-flex rounded-full bg-white p-1 shadow-sm ring-1 ring-black/5" role="tablist">
        {tabs.map((item) => (
          <button
            key={item.key}
            type="button"
            role="tab"
            aria-selected={tab === item.key}
            onClick={() => setTab(item.key)}
            className={`rounded-full px-5 py-2 text-sm font-semibold transition ${
              tab === item.key ? 'bg-brand-600 text-white' : 'text-muted hover:text-ink'
            }`}
          >
            {item.label} <span className="opacity-70">({item.count})</span>
          </button>
        ))}
      </div>

      {shown.length === 0 ? (
        tab === 'upcoming' ? (
          <EmptyState
            title="Nu ai programări viitoare"
            action={
              <div className="flex flex-col gap-3 sm:flex-row">
                <ButtonLink to="/medici">Alege un medic</ButtonLink>
                <ButtonLink to="/asistent" variant="secondary">
                  <Icon name="sparkle" className="h-4 w-4 text-brand-600" /> Întreabă asistentul
                </ButtonLink>
              </div>
            }
          >
            Nu știi la ce specialist să mergi? Asistentul AI îți poate recomanda o specialitate.
          </EmptyState>
        ) : (
          <EmptyState icon="clock" title="Istoricul este gol">
            Aici vor apărea programările trecute și cele anulate.
          </EmptyState>
        )
      ) : (
        <ul className="space-y-4">
          {shown.map((appointment) => (
            <AppointmentCard
              key={appointment.id}
              appointment={appointment}
              highlighted={appointment.id === bookedId && notice === 'booked'}
              onCancelled={replaceAppointment}
            />
          ))}
        </ul>
      )}
    </div>
  )
}
