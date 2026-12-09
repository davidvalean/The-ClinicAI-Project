import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../api/client'
import DoctorAvatar from '../components/DoctorAvatar'
import Icon from '../components/Icon'
import { CalendarIllustration, ChatIllustration, PulseIllustration } from '../components/Illustrations'
import { ButtonLink, Spinner } from '../components/ui'
import SpecialtyIcon from '../components/SpecialtyIcon'
import { specialtyLabel } from '../utils/specialties'

// Big rounded cards at the top of the page, each one a shortcut to a part of the site.
// fullBleed = the picture fills the whole card (doctor portrait) and the title sits on a dark fade;
// otherwise the picture stays above the title. light = pale card with dark text.
function HeroCard({ to, title, className, fullBleed = false, light = false, children }) {
  return (
    <Link
      to={to}
      className={`group relative flex h-[400px] w-[78vw] shrink-0 snap-start flex-col overflow-hidden rounded-[2rem] sm:w-auto xl:h-[440px] ${className}`}
    >
      <div className={`absolute inset-x-0 top-0 transition duration-500 group-hover:scale-105 ${fullBleed ? 'bottom-0' : 'bottom-32 p-4'}`}>
        {children}
      </div>
      {fullBleed && <div className="absolute inset-x-0 bottom-0 h-1/2 bg-gradient-to-t from-black/65 via-black/30 to-transparent" />}
      <h2
        className={`relative mt-auto p-6 font-display text-2xl leading-tight font-bold sm:p-7 ${light ? 'text-ink' : 'text-white drop-shadow'}`}
      >
        {title}
      </h2>
    </Link>
  )
}

const STEPS = [
  { icon: 'chat', title: 'Describe how you feel', text: 'Tell the AI assistant your symptoms, in your own words.' },
  { icon: 'sparkle', title: 'Get a recommendation', text: 'The assistant tells you which specialty to see. It does not diagnose.' },
  { icon: 'calendar', title: 'Book an appointment', text: 'Pick a doctor and a free time in the next few days.' },
]

export default function HomePage() {
  const [specialties, setSpecialties] = useState([])
  const [doctors, setDoctors] = useState([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    Promise.all([api.get('/specialties'), api.get('/doctors')])
      .then(([specialtiesResponse, doctorsResponse]) => {
        setSpecialties(specialtiesResponse.data)
        setDoctors(doctorsResponse.data)
      })
      .catch(() => {
        // The home page still works without these lists; the sections below simply stay empty.
      })
      .finally(() => setLoading(false))
  }, [])

  const doctorsPerSpecialty = doctors.reduce((counts, doctor) => {
    counts[doctor.specialtyId] = (counts[doctor.specialtyId] ?? 0) + 1
    return counts
  }, {})
  const featuredDoctors = doctors.slice(0, 4)
  const heroDoctor = doctors.find((doctor) => doctor.firstName.endsWith('a')) ?? doctors[0]

  return (
    <div className="space-y-20">
      {/* hero cards: horizontal scroll on phones, 4 columns on large screens */}
      <section className="-mx-3 flex snap-x scroll-px-3 gap-4 overflow-x-auto px-3 pb-2 sm:mx-0 sm:grid sm:grid-cols-2 sm:overflow-visible sm:px-0 xl:grid-cols-4">
        <HeroCard to="/asistent" title="The AI assistant points you to the right doctor" className="bg-brand-600">
          <ChatIllustration />
        </HeroCard>
        <HeroCard to="/medici" title="Experienced doctors, close to you" className="bg-brand-50" fullBleed>
          <DoctorAvatar seed={heroDoctor?.id ?? 3} gender={heroDoctor?.gender ?? 'FEMALE'} age={heroDoctor?.age} firstName={heroDoctor?.firstName ?? 'Maria'} className="h-full w-full" rounded="" cover />
        </HeroCard>
        <HeroCard to="/medici" title="Book online in two minutes" className="bg-sky-50" light>
          <CalendarIllustration />
        </HeroCard>
        <HeroCard to="/specialitati" title="Eight specialties in one place" className="bg-teal-50" light>
          <PulseIllustration />
        </HeroCard>
      </section>

      {/* main actions */}
      <section className="grid gap-4 rounded-[2rem] bg-white p-6 shadow-sm ring-1 ring-black/5 sm:p-10 lg:grid-cols-[1.3fr_1fr] lg:items-center">
        <div>
          <h1 className="font-display text-3xl sm:text-5xl">
            Your health, <span className="text-brand-600">on your schedule.</span>
          </h1>
          <p className="mt-4 max-w-xl text-lg text-muted">
            Find the right doctor, see the free times and book without phone calls. Not sure which specialist to see? Ask
            our AI assistant.
          </p>
        </div>
        <div className="flex flex-col gap-3 sm:flex-row lg:flex-col">
          <ButtonLink to="/medici" className="py-4 text-base">
            <Icon name="calendar" /> Book an appointment
          </ButtonLink>
          <ButtonLink to="/asistent" variant="secondary" className="py-4 text-base">
            <Icon name="sparkle" className="h-5 w-5 text-brand-600" /> Ask the AI assistant
          </ButtonLink>
        </div>
      </section>

      {/* how it works */}
      <section>
        <h2 className="mb-8 font-display text-3xl">How it works</h2>
        <ol className="grid gap-4 md:grid-cols-3">
          {STEPS.map((step, index) => (
            <li key={step.title} className="rounded-3xl bg-white p-7 shadow-sm ring-1 ring-black/5">
              <div className="mb-5 flex items-center justify-between">
                <span className="grid h-12 w-12 place-items-center rounded-2xl bg-brand-50 text-brand-600">
                  <Icon name={step.icon} className="h-6 w-6" />
                </span>
                <span className="font-display text-5xl text-black/10">{index + 1}</span>
              </div>
              <h3 className="text-lg font-semibold">{step.title}</h3>
              <p className="mt-1 text-muted">{step.text}</p>
            </li>
          ))}
        </ol>
      </section>

      {/* specialties */}
      <section>
        <div className="mb-8 flex items-end justify-between gap-4">
          <h2 className="font-display text-3xl">Specialties</h2>
          <Link to="/specialitati" className="flex items-center gap-1 font-semibold text-brand-600 hover:text-brand-700">
            All <Icon name="arrow" className="h-4 w-4" />
          </Link>
        </div>
        {loading ? (
          <div className="flex justify-center py-10">
            <Spinner />
          </div>
        ) : (
          <div className="grid grid-cols-2 gap-4 md:grid-cols-4">
            {specialties.map((specialty) => (
              <Link
                key={specialty.id}
                to={`/medici?specialitate=${specialty.id}`}
                className="group rounded-3xl bg-white p-6 shadow-sm ring-1 ring-black/5 transition hover:-translate-y-0.5 hover:shadow-md"
              >
                <span className="mb-4 grid h-12 w-12 place-items-center rounded-2xl bg-brand-50 text-brand-600 transition group-hover:bg-brand-600 group-hover:text-white">
                  <SpecialtyIcon name={specialty.name} />
                </span>
                <h3 className="font-semibold">{specialtyLabel(specialty.name)}</h3>
                <p className="text-sm text-muted">
                  {doctorsPerSpecialty[specialty.id] ?? 0} {doctorsPerSpecialty[specialty.id] === 1 ? 'doctor' : 'doctors'}
                </p>
              </Link>
            ))}
          </div>
        )}
      </section>

      {/* doctors */}
      {featuredDoctors.length > 0 && (
        <section>
          <div className="mb-8 flex items-end justify-between gap-4">
            <h2 className="font-display text-3xl">Our doctors</h2>
            <Link to="/medici" className="flex items-center gap-1 font-semibold text-brand-600 hover:text-brand-700">
              All doctors <Icon name="arrow" className="h-4 w-4" />
            </Link>
          </div>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {featuredDoctors.map((doctor) => (
              <Link
                key={doctor.id}
                to={`/medici/${doctor.id}`}
                className="group overflow-hidden rounded-3xl bg-white shadow-sm ring-1 ring-black/5 transition hover:shadow-md"
              >
                <DoctorAvatar seed={doctor.id} gender={doctor.gender} age={doctor.age} firstName={doctor.firstName} className="aspect-square w-full" rounded="" />
                <div className="p-5">
                  <h3 className="font-semibold group-hover:text-brand-600">
                    Dr. {doctor.firstName} {doctor.lastName}
                  </h3>
                  <p className="text-sm text-muted">{specialtyLabel(doctor.specialtyName)}</p>
                </div>
              </Link>
            ))}
          </div>
        </section>
      )}

      {/* AI safety note */}
      <section className="flex flex-col items-start gap-5 rounded-[2rem] bg-brand-600 p-8 text-white sm:flex-row sm:items-center sm:p-12">
        <span className="grid h-14 w-14 shrink-0 place-items-center rounded-2xl bg-white/15">
          <Icon name="shield" className="h-7 w-7" />
        </span>
        <div className="flex-1">
          <h2 className="font-display text-2xl">The AI assistant guides you, the doctor examines you</h2>
          <p className="mt-2 text-white/85">
            The assistant recommends a specialty, it does not diagnose. For chest pain, difficulty breathing or loss of
            consciousness, call 112 immediately.
          </p>
        </div>
        <ButtonLink to="/asistent" variant="secondary" className="shrink-0">
          Try the assistant
        </ButtonLink>
      </section>
    </div>
  )
}
