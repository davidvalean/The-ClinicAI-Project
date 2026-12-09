import { useCallback, useEffect, useState } from 'react'
import { api, errorMessage } from '../api/client'
import DoctorAvatar from '../components/DoctorAvatar'
import FormField from '../components/FormField'
import Icon from '../components/Icon'
import { Alert, Button, Card, EmptyState, LoadingBlock, PageHeader, Spinner } from '../components/ui'
import { shortTime } from '../utils/dates'
import { specialtyLabel } from '../utils/specialties'
import { birthDateError, earliestBirthDate, latestAdultBirthDate } from '../utils/validation'

// Owner: Stefan (B). Admin panel with three tabs:
// - Statistics: GET /api/admin/stats/specialties?from=&to= and /api/admin/stats/monthly?year=
// - Doctors: GET /api/doctors, GET /api/doctors/{id}, POST /api/doctors, PUT /api/doctors/{id}
// - Specialties: GET /api/specialties, POST /api/specialties, PUT /api/specialties/{id}

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec']

const WEEK = [
  ['MONDAY', 'Monday'],
  ['TUESDAY', 'Tuesday'],
  ['WEDNESDAY', 'Wednesday'],
  ['THURSDAY', 'Thursday'],
  ['FRIDAY', 'Friday'],
  ['SATURDAY', 'Saturday'],
  ['SUNDAY', 'Sunday'],
]

const TEXTAREA_CLASS =
  'w-full resize-y rounded-2xl border border-black/10 bg-white px-4 py-3 text-[15px] text-ink outline-none focus:border-brand-400 focus:ring-4 focus:ring-brand-50'
const SELECT_CLASS =
  'w-full rounded-2xl border border-black/10 bg-white px-4 py-3 text-[15px] text-ink outline-none focus:border-brand-400 focus:ring-4 focus:ring-brand-50'

// ---------- Statistics ----------

function StatTile({ label, value, hint }) {
  return (
    <div className="rounded-3xl bg-white p-5 shadow-sm ring-1 ring-black/5">
      <p className="text-sm text-muted">{label}</p>
      <p className="mt-1 font-display text-4xl">{value}</p>
      {hint && <p className="mt-1 text-xs text-muted">{hint}</p>}
    </div>
  )
}

function breakdown(row) {
  return `${row.scheduled} scheduled · ${row.completed} completed · ${row.cancelled} cancelled`
}

// Horizontal bars, one per specialty, sorted by the backend from most to fewest appointments.
// Single series, so one colour and no legend; the exact numbers are on the bars and in the tooltip.
function SpecialtyBars({ rows }) {
  const max = Math.max(1, ...rows.map((row) => row.total))
  return (
    <ul className="space-y-3">
      {rows.map((row) => (
        <li key={row.specialtyId} className="group grid grid-cols-[8rem_1fr] items-center gap-3 sm:grid-cols-[11rem_1fr]" title={breakdown(row)}>
          <span className="truncate text-sm">{specialtyLabel(row.specialtyName)}</span>
          <span className="flex items-center gap-2">
            <span
              className="h-5 rounded-r-[4px] bg-brand-600 transition group-hover:bg-brand-700"
              style={{ width: `${(row.total / max) * 85}%`, minWidth: row.total > 0 ? '4px' : 0 }}
            />
            <span className="text-sm font-semibold tabular-nums">{row.total}</span>
          </span>
        </li>
      ))}
    </ul>
  )
}

// Vertical columns for the 12 months of the selected year, with a tooltip on hover or focus.
function MonthlyColumns({ rows }) {
  const [active, setActive] = useState(null)
  const max = Math.max(1, ...rows.map((row) => row.total))
  const gridLines = [1, 0.5]
  return (
    <div className="relative">
      <div className="relative flex h-56 items-end gap-1.5 border-b border-black/10 sm:gap-3">
        {gridLines.map((fraction) => (
          <div key={fraction} className="pointer-events-none absolute inset-x-0 border-t border-dashed border-black/5" style={{ bottom: `${fraction * 100}%` }}>
            <span className="absolute -top-2.5 left-0 bg-white pr-1 text-[10px] text-muted tabular-nums">{Math.round(max * fraction)}</span>
          </div>
        ))}
        {rows.map((row) => (
          <button
            key={row.month}
            type="button"
            className="relative flex h-full flex-1 items-end justify-center outline-none"
            onMouseEnter={() => setActive(row.month)}
            onMouseLeave={() => setActive(null)}
            onFocus={() => setActive(row.month)}
            onBlur={() => setActive(null)}
            aria-label={`${MONTHS[row.month - 1]}: ${row.total} appointments (${breakdown(row)})`}
          >
            <span
              className={`w-full max-w-10 rounded-t-[4px] transition ${active === row.month ? 'bg-brand-700' : 'bg-brand-600'}`}
              style={{ height: `${(row.total / max) * 100}%`, minHeight: row.total > 0 ? '4px' : 0 }}
            />
            {active === row.month && (
              <span className="absolute bottom-full z-10 mb-2 w-max max-w-48 rounded-xl bg-ink px-3 py-2 text-left text-xs text-white shadow-lg">
                <span className="block font-semibold">
                  {MONTHS[row.month - 1]}: {row.total} appointments
                </span>
                <span className="block text-white/75">{breakdown(row)}</span>
              </span>
            )}
          </button>
        ))}
      </div>
      <div className="mt-2 flex gap-1.5 sm:gap-3">
        {rows.map((row) => (
          <span key={row.month} className="flex-1 text-center text-[11px] text-muted">
            {MONTHS[row.month - 1]}
          </span>
        ))}
      </div>
    </div>
  )
}

function StatsTab() {
  const [currentYear] = useState(() => new Date().getFullYear())
  const [year, setYear] = useState(currentYear)
  const [state, setState] = useState({ year: null, bySpecialty: [], monthly: [], error: '' })

  useEffect(() => {
    let cancelled = false
    Promise.all([
      api.get('/admin/stats/specialties', { params: { from: `${year}-01-01`, to: `${year}-12-31` } }),
      api.get('/admin/stats/monthly', { params: { year } }),
    ])
      .then(([specialties, monthly]) => !cancelled && setState({ year, bySpecialty: specialties.data, monthly: monthly.data, error: '' }))
      .catch((error) => !cancelled && setState({ year, bySpecialty: [], monthly: [], error: errorMessage(error, 'Could not load the statistics.') }))
    return () => {
      cancelled = true
    }
  }, [year])

  const loading = state.year !== year
  const totals = state.monthly.reduce(
    (sum, row) => ({
      total: sum.total + row.total,
      scheduled: sum.scheduled + row.scheduled,
      completed: sum.completed + row.completed,
      cancelled: sum.cancelled + row.cancelled,
    }),
    { total: 0, scheduled: 0, completed: 0, cancelled: 0 },
  )
  const percent = (value) => (totals.total ? `${Math.round((value / totals.total) * 100)}% of all` : ' ')

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center gap-3">
        <label htmlFor="stats-year" className="text-sm font-medium">
          Year
        </label>
        <select id="stats-year" value={year} onChange={(event) => setYear(Number(event.target.value))} className={`${SELECT_CLASS} !w-32 !py-2`}>
          {[currentYear + 1, currentYear, currentYear - 1, currentYear - 2].map((option) => (
            <option key={option} value={option}>
              {option}
            </option>
          ))}
        </select>
      </div>

      {loading ? (
        <LoadingBlock text="Loading the statistics..." />
      ) : state.error ? (
        <Alert>{state.error}</Alert>
      ) : (
        <>
          <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
            <StatTile label="Appointments" value={totals.total} hint={`in ${year}`} />
            <StatTile label="Scheduled" value={totals.scheduled} hint={percent(totals.scheduled)} />
            <StatTile label="Completed" value={totals.completed} hint={percent(totals.completed)} />
            <StatTile label="Cancelled" value={totals.cancelled} hint={percent(totals.cancelled)} />
          </div>

          <div className="grid gap-6 xl:grid-cols-2">
            <Card className="sm:p-8">
              <h2 className="text-lg font-semibold">Appointments per month</h2>
              <p className="mb-6 text-sm text-muted">All statuses, {year}. Hover a month for details.</p>
              <MonthlyColumns rows={state.monthly} />
            </Card>
            <Card className="sm:p-8">
              <h2 className="text-lg font-semibold">Appointments per specialty</h2>
              <p className="mb-6 text-sm text-muted">All statuses, {year}. Hover a bar for details.</p>
              {state.bySpecialty.length === 0 ? <p className="text-sm text-muted">No specialties yet.</p> : <SpecialtyBars rows={state.bySpecialty} />}
            </Card>
          </div>

          <details className="rounded-3xl bg-white p-5 shadow-sm ring-1 ring-black/5 sm:px-8">
            <summary className="cursor-pointer text-sm font-semibold">Show the numbers as a table</summary>
            <div className="mt-4 overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="text-muted">
                  <tr>
                    <th className="py-2 pr-4 font-medium">Specialty</th>
                    <th className="py-2 pr-4 text-right font-medium">Total</th>
                    <th className="py-2 pr-4 text-right font-medium">Scheduled</th>
                    <th className="py-2 pr-4 text-right font-medium">Completed</th>
                    <th className="py-2 text-right font-medium">Cancelled</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-black/5 tabular-nums">
                  {state.bySpecialty.map((row) => (
                    <tr key={row.specialtyId}>
                      <td className="py-2 pr-4">{specialtyLabel(row.specialtyName)}</td>
                      <td className="py-2 pr-4 text-right font-semibold">{row.total}</td>
                      <td className="py-2 pr-4 text-right">{row.scheduled}</td>
                      <td className="py-2 pr-4 text-right">{row.completed}</td>
                      <td className="py-2 text-right">{row.cancelled}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </details>
        </>
      )}
    </div>
  )
}

// ---------- Doctors ----------

const EMPTY_DOCTOR = { firstName: '', lastName: '', email: '', password: '', phone: '', gender: '', birthDate: '', specialtyId: '', bio: '' }

// The doctor's sex is required: it decides how the avatar is drawn.
const GENDERS = [
  ['FEMALE', 'Female'],
  ['MALE', 'Male'],
]

function emptySchedule() {
  return Object.fromEntries(WEEK.map(([key]) => [key, { enabled: false, startTime: '09:00', endTime: '17:00' }]))
}

function validateDoctor(form, schedule, isNew) {
  const errors = {}
  if (!form.firstName.trim()) errors.firstName = 'Enter the first name.'
  if (!form.lastName.trim()) errors.lastName = 'Enter the last name.'
  if (isNew) {
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) errors.email = 'Enter a valid email address.'
    if (form.password.length < 8 || form.password.length > 72) errors.password = 'The password must have 8-72 characters.'
  }
  if (!form.gender) errors.gender = 'Choose the sex of the doctor.'
  const birthError = birthDateError(form.birthDate, 'The doctor')
  if (birthError) errors.birthDate = birthError
  if (!form.specialtyId) errors.specialtyId = 'Choose a specialty.'
  if (form.bio.length > 1000) errors.bio = 'The description can have at most 1000 characters.'
  const badDay = WEEK.find(([key]) => schedule[key].enabled && schedule[key].startTime >= schedule[key].endTime)
  if (badDay) errors.schedule = `${badDay[1]}: the start time must be before the end time.`
  return errors
}

// Create (doctorId = null) or edit a doctor, including the weekly schedule.
function DoctorForm({ doctorId, specialties, onSaved, onCancel }) {
  const isNew = doctorId === null
  const [loading, setLoading] = useState(!isNew)
  const [form, setForm] = useState(EMPTY_DOCTOR)
  const [schedule, setSchedule] = useState(emptySchedule)
  const [errors, setErrors] = useState({})
  const [serverError, setServerError] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    if (isNew) return undefined
    let cancelled = false
    // The admin-only endpoint also returns the full birth date (public profiles only show the age).
    api
      .get(`/doctors/${doctorId}/admin`)
      .then(({ data }) => {
        if (cancelled) return
        setForm({
          ...EMPTY_DOCTOR,
          firstName: data.firstName,
          lastName: data.lastName,
          gender: data.gender ?? '',
          birthDate: data.birthDate ?? '',
          specialtyId: String(data.specialtyId),
          bio: data.bio ?? '',
        })
        const loaded = emptySchedule()
        for (const entry of data.schedule ?? []) {
          loaded[entry.dayOfWeek] = { enabled: true, startTime: shortTime(entry.startTime), endTime: shortTime(entry.endTime) }
        }
        setSchedule(loaded)
        setLoading(false)
      })
      .catch((error) => {
        if (!cancelled) {
          setServerError(errorMessage(error, 'Could not load the doctor.'))
          setLoading(false)
        }
      })
    return () => {
      cancelled = true
    }
  }, [doctorId, isNew])

  const update = (field) => (event) => {
    setForm((current) => ({ ...current, [field]: event.target.value }))
    setErrors((current) => ({ ...current, [field]: undefined }))
  }

  const updateDay = (key, changes) => {
    setSchedule((current) => ({ ...current, [key]: { ...current[key], ...changes } }))
    setErrors((current) => ({ ...current, schedule: undefined }))
  }

  async function handleSubmit(event) {
    event.preventDefault()
    const found = validateDoctor(form, schedule, isNew)
    setErrors(found)
    setServerError('')
    if (Object.keys(found).length > 0) return

    const body = {
      firstName: form.firstName.trim(),
      lastName: form.lastName.trim(),
      phone: form.phone.trim() || null,
      gender: form.gender,
      birthDate: form.birthDate,
      specialtyId: Number(form.specialtyId),
      bio: form.bio.trim() || null,
      schedule: WEEK.filter(([key]) => schedule[key].enabled).map(([key]) => ({
        dayOfWeek: key,
        startTime: schedule[key].startTime,
        endTime: schedule[key].endTime,
      })),
    }

    setSaving(true)
    try {
      if (isNew) {
        await api.post('/doctors', { ...body, email: form.email.trim(), password: form.password })
      } else {
        await api.put(`/doctors/${doctorId}`, body)
      }
      onSaved(isNew ? 'The doctor was added.' : 'The doctor was updated.')
    } catch (error) {
      if (error.response?.status === 409) {
        setErrors({ email: 'An account with this email address already exists.' })
      } else {
        setServerError(errorMessage(error))
      }
      setSaving(false)
    }
  }

  if (loading) {
    return (
      <Card>
        <LoadingBlock text="Loading the doctor..." />
      </Card>
    )
  }

  return (
    <Card className="sm:p-8">
      <form onSubmit={handleSubmit} noValidate className="space-y-5">
        <div className="flex items-center justify-between gap-4">
          <h2 className="text-xl font-semibold">{isNew ? 'Add a doctor' : 'Edit doctor'}</h2>
          <Button type="button" variant="ghost" className="!px-3" onClick={onCancel} aria-label="Close the form">
            <Icon name="close" className="h-5 w-5" />
          </Button>
        </div>
        {serverError && <Alert>{serverError}</Alert>}

        <div className="grid gap-5 sm:grid-cols-2">
          <FormField label="First name" value={form.firstName} onChange={update('firstName')} error={errors.firstName} />
          <FormField label="Last name" value={form.lastName} onChange={update('lastName')} error={errors.lastName} />
          {isNew && (
            <>
              <FormField label="Email (used to sign in)" type="email" autoComplete="off" value={form.email} onChange={update('email')} error={errors.email} />
              <FormField
                label="Initial password"
                type="password"
                autoComplete="new-password"
                hint="8-72 characters. Give it to the doctor."
                value={form.password}
                onChange={update('password')}
                error={errors.password}
              />
            </>
          )}
          <fieldset>
            <legend className="mb-1.5 block text-sm font-medium">Sex</legend>
            <div className="flex gap-3" role="radiogroup" aria-invalid={Boolean(errors.gender)}>
              {GENDERS.map(([value, label]) => (
                <label
                  key={value}
                  className={`flex flex-1 cursor-pointer items-center justify-center gap-2 rounded-2xl border px-4 py-3 text-[15px] transition has-[:focus-visible]:ring-4 has-[:focus-visible]:ring-brand-50 ${
                    form.gender === value ? 'border-brand-400 bg-brand-50 font-semibold text-brand-700' : 'border-black/10 bg-white'
                  }`}
                >
                  <input type="radio" name="doctor-gender" value={value} checked={form.gender === value} onChange={update('gender')} className="sr-only" />
                  {label}
                </label>
              ))}
            </div>
            {errors.gender && <p className="mt-1.5 text-sm text-brand-700">{errors.gender}</p>}
          </fieldset>
          <FormField
            label="Date of birth"
            type="date"
            min={earliestBirthDate()}
            max={latestAdultBirthDate()}
            hint="At least 18 years old. Used for the avatar; only the age is shown publicly."
            value={form.birthDate}
            onChange={update('birthDate')}
            error={errors.birthDate}
          />
          <FormField
            label="Phone (optional)"
            type="tel"
            value={form.phone}
            onChange={update('phone')}
            hint={isNew ? undefined : 'The current number is not shown by the API. Saving replaces it with this value.'}
          />
          <div>
            <label htmlFor="doctor-specialty" className="mb-1.5 block text-sm font-medium">
              Specialty
            </label>
            <select id="doctor-specialty" value={form.specialtyId} onChange={update('specialtyId')} className={SELECT_CLASS} aria-invalid={Boolean(errors.specialtyId)}>
              <option value="">Choose a specialty</option>
              {specialties.map((specialty) => (
                <option key={specialty.id} value={specialty.id}>
                  {specialtyLabel(specialty.name)}
                </option>
              ))}
            </select>
            {errors.specialtyId && <p className="mt-1.5 text-sm text-brand-700">{errors.specialtyId}</p>}
          </div>
        </div>

        <div>
          <label htmlFor="doctor-bio" className="mb-1.5 block text-sm font-medium">
            Description (optional)
          </label>
          <textarea id="doctor-bio" rows={3} maxLength={1000} value={form.bio} onChange={update('bio')} className={TEXTAREA_CLASS} />
          {errors.bio && <p className="mt-1.5 text-sm text-brand-700">{errors.bio}</p>}
        </div>

        <fieldset>
          <legend className="mb-2 text-sm font-medium">Weekly hours</legend>
          <ul className="divide-y divide-black/5 rounded-2xl bg-canvas px-4">
            {WEEK.map(([key, label]) => {
              const day = schedule[key]
              return (
                <li key={key} className="flex flex-wrap items-center gap-3 py-2.5">
                  <label className="flex w-32 items-center gap-2 text-sm">
                    <input type="checkbox" checked={day.enabled} onChange={(event) => updateDay(key, { enabled: event.target.checked })} className="h-4 w-4 accent-brand-600" />
                    {label}
                  </label>
                  {day.enabled ? (
                    <span className="flex items-center gap-2 text-sm">
                      <input
                        type="time"
                        step="1800"
                        value={day.startTime}
                        onChange={(event) => updateDay(key, { startTime: event.target.value })}
                        className="rounded-xl border border-black/10 bg-white px-2 py-1"
                        aria-label={`${label} start time`}
                      />
                      to
                      <input
                        type="time"
                        step="1800"
                        value={day.endTime}
                        onChange={(event) => updateDay(key, { endTime: event.target.value })}
                        className="rounded-xl border border-black/10 bg-white px-2 py-1"
                        aria-label={`${label} end time`}
                      />
                    </span>
                  ) : (
                    <span className="text-sm text-muted">Closed</span>
                  )}
                </li>
              )
            })}
          </ul>
          {errors.schedule && <p className="mt-1.5 text-sm text-brand-700">{errors.schedule}</p>}
        </fieldset>

        <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
          <Button type="button" variant="secondary" onClick={onCancel} disabled={saving}>
            Cancel
          </Button>
          <Button type="submit" loading={saving}>
            <Icon name="check" className="h-4 w-4" /> {isNew ? 'Add doctor' : 'Save changes'}
          </Button>
        </div>
      </form>
    </Card>
  )
}

function DoctorsTab({ specialties }) {
  const [doctors, setDoctors] = useState(null)
  const [error, setError] = useState('')
  // null = no form, 'new' = add form, a number = edit that doctor.
  const [editing, setEditing] = useState(null)
  const [notice, setNotice] = useState('')

  const load = useCallback(() => {
    api
      .get('/doctors')
      .then(({ data }) => setDoctors(data))
      .catch((loadError) => setError(errorMessage(loadError, 'Could not load the doctors.')))
  }, [])

  useEffect(() => {
    load()
  }, [load])

  function saved(message) {
    setEditing(null)
    setNotice(message)
    load()
  }

  return (
    <div className="space-y-6">
      {notice && <Alert type="success">{notice}</Alert>}

      {editing !== null ? (
        <DoctorForm
          key={editing}
          doctorId={editing === 'new' ? null : editing}
          specialties={specialties}
          onSaved={saved}
          onCancel={() => setEditing(null)}
        />
      ) : (
        <div className="flex justify-end">
          <Button
            onClick={() => {
              setNotice('')
              setEditing('new')
            }}
          >
            <Icon name="plus" className="h-4 w-4" /> Add doctor
          </Button>
        </div>
      )}

      {error ? (
        <Alert>{error}</Alert>
      ) : doctors === null ? (
        <LoadingBlock text="Loading the doctors..." />
      ) : doctors.length === 0 ? (
        <EmptyState icon="stethoscope" title="No doctors yet">
          Add the first doctor with the button above.
        </EmptyState>
      ) : (
        <ul className="divide-y divide-black/5 overflow-hidden rounded-3xl bg-white shadow-sm ring-1 ring-black/5">
          {doctors.map((doctor) => (
            <li key={doctor.id} className="flex items-center gap-4 px-5 py-4">
              <DoctorAvatar seed={doctor.id} gender={doctor.gender} age={doctor.age} firstName={doctor.firstName} className="h-11 w-11" />
              <div className="min-w-0 flex-1">
                <p className="truncate font-semibold">
                  Dr. {doctor.firstName} {doctor.lastName}
                </p>
                <p className="text-sm text-muted">{specialtyLabel(doctor.specialtyName)}</p>
              </div>
              <Button
                variant="secondary"
                className="!py-2"
                onClick={() => {
                  setNotice('')
                  setEditing(doctor.id)
                  window.scrollTo({ top: 0, behavior: 'smooth' })
                }}
              >
                Edit
              </Button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

// ---------- Specialties ----------

function SpecialtyForm({ specialty, onSaved, onCancel }) {
  const isNew = !specialty
  const [name, setName] = useState(specialty?.name ?? '')
  const [description, setDescription] = useState(specialty?.description ?? '')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  async function handleSubmit(event) {
    event.preventDefault()
    if (!name.trim()) {
      setError('Enter a name.')
      return
    }
    setSaving(true)
    setError('')
    const body = { name: name.trim(), description: description.trim() || null }
    try {
      if (isNew) {
        await api.post('/specialties', body)
      } else {
        await api.put(`/specialties/${specialty.id}`, body)
      }
      onSaved(isNew ? 'The specialty was added.' : 'The specialty was updated.')
    } catch (saveError) {
      setError(saveError.response?.status === 409 ? 'A specialty with this name already exists.' : errorMessage(saveError))
      setSaving(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-4">
      {error && <Alert>{error}</Alert>}
      <FormField label="Name" maxLength={100} value={name} onChange={(event) => setName(event.target.value)} hint="Stored as written, e.g. Cardiology." />
      <div>
        <label htmlFor={`specialty-description-${specialty?.id ?? 'new'}`} className="mb-1.5 block text-sm font-medium">
          Description (optional)
        </label>
        <textarea
          id={`specialty-description-${specialty?.id ?? 'new'}`}
          rows={2}
          maxLength={1000}
          value={description}
          onChange={(event) => setDescription(event.target.value)}
          className={TEXTAREA_CLASS}
        />
      </div>
      <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
        <Button type="button" variant="secondary" onClick={onCancel} disabled={saving}>
          Cancel
        </Button>
        <Button type="submit" loading={saving}>
          <Icon name="check" className="h-4 w-4" /> {isNew ? 'Add specialty' : 'Save changes'}
        </Button>
      </div>
    </form>
  )
}

function SpecialtiesTab({ specialties, error, onChanged }) {
  // null = nothing open, 'new' = add form, a number = edit that specialty.
  const [editing, setEditing] = useState(null)
  const [notice, setNotice] = useState('')

  function saved(message) {
    setEditing(null)
    setNotice(message)
    onChanged()
  }

  return (
    <div className="space-y-6">
      {notice && <Alert type="success">{notice}</Alert>}

      {editing === 'new' ? (
        <Card className="sm:p-8">
          <h2 className="mb-4 text-xl font-semibold">Add a specialty</h2>
          <SpecialtyForm onSaved={saved} onCancel={() => setEditing(null)} />
        </Card>
      ) : (
        <div className="flex justify-end">
          <Button
            onClick={() => {
              setNotice('')
              setEditing('new')
            }}
          >
            <Icon name="plus" className="h-4 w-4" /> Add specialty
          </Button>
        </div>
      )}

      {error ? (
        <Alert>{error}</Alert>
      ) : specialties === null ? (
        <LoadingBlock text="Loading the specialties..." />
      ) : specialties.length === 0 ? (
        <EmptyState icon="stethoscope" title="No specialties yet">
          Add the first specialty with the button above.
        </EmptyState>
      ) : (
        <ul className="space-y-3">
          {specialties.map((specialty) => (
            <li key={specialty.id} className="rounded-3xl bg-white p-5 shadow-sm ring-1 ring-black/5">
              {editing === specialty.id ? (
                <SpecialtyForm specialty={specialty} onSaved={saved} onCancel={() => setEditing(null)} />
              ) : (
                <div className="flex items-start gap-4">
                  <div className="min-w-0 flex-1">
                    <p className="font-semibold">{specialtyLabel(specialty.name)}</p>
                    <p className="text-sm text-muted">{specialty.description || 'No description.'}</p>
                  </div>
                  <Button
                    variant="secondary"
                    className="!py-2"
                    onClick={() => {
                      setNotice('')
                      setEditing(specialty.id)
                    }}
                  >
                    Edit
                  </Button>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

// ---------- Page ----------

const TABS = [
  { key: 'stats', label: 'Statistics', icon: 'heart' },
  { key: 'doctors', label: 'Doctors', icon: 'stethoscope' },
  { key: 'specialties', label: 'Specialties', icon: 'plus' },
]

export default function AdminPage() {
  const [tab, setTab] = useState('stats')
  const [specialties, setSpecialties] = useState(null)
  const [specialtiesError, setSpecialtiesError] = useState('')

  // Shared by the doctors tab (specialty dropdown) and the specialties tab.
  const loadSpecialties = useCallback(() => {
    api
      .get('/specialties')
      .then(({ data }) => {
        setSpecialties(data)
        setSpecialtiesError('')
      })
      .catch((error) => setSpecialtiesError(errorMessage(error, 'Could not load the specialties.')))
  }, [])

  useEffect(() => {
    loadSpecialties()
  }, [loadSpecialties])

  return (
    <div className="pb-10">
      <PageHeader eyebrow="Admin" title="Administration">
        See how the clinic is doing and manage its doctors and specialties.
      </PageHeader>

      <div className="mb-8 flex overflow-x-auto rounded-full bg-white p-1 shadow-sm ring-1 ring-black/5 sm:inline-flex" role="tablist">
        {TABS.map((item) => (
          <button
            key={item.key}
            type="button"
            role="tab"
            aria-selected={tab === item.key}
            onClick={() => setTab(item.key)}
            className={`flex shrink-0 items-center gap-2 rounded-full px-5 py-2 text-sm font-semibold transition ${
              tab === item.key ? 'bg-brand-600 text-white' : 'text-muted hover:text-ink'
            }`}
          >
            <Icon name={item.icon} className="h-4 w-4" /> {item.label}
          </button>
        ))}
      </div>

      {tab === 'stats' && <StatsTab />}
      {tab === 'doctors' &&
        (specialties === null && !specialtiesError ? (
          <div className="flex justify-center py-10">
            <Spinner />
          </div>
        ) : (
          <DoctorsTab specialties={specialties ?? []} />
        ))}
      {tab === 'specialties' && <SpecialtiesTab specialties={specialties} error={specialtiesError} onChanged={loadSpecialties} />}
    </div>
  )
}
