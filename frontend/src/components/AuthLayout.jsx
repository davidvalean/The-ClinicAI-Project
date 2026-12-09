import DoctorAvatar from './DoctorAvatar'
import Icon from './Icon'

const BENEFITS = [
  { icon: 'calendar', text: 'Online booking, no phone calls' },
  { icon: 'sparkle', text: 'An AI assistant that points you to the right specialist' },
  { icon: 'clock', text: 'All your appointments in one place' },
]

// Two-column frame for the login and register pages: a red welcome panel and the form.
export default function AuthLayout({ title, subtitle, children }) {
  return (
    <div className="grid overflow-hidden rounded-[2rem] bg-white shadow-sm ring-1 ring-black/5 lg:grid-cols-[1fr_1.1fr]">
      <aside className="relative hidden flex-col justify-between overflow-hidden bg-brand-600 p-10 text-white lg:flex">
        <div className="absolute -top-16 -right-16 h-64 w-64 rounded-full bg-white/10" />
        <div className="absolute -bottom-24 -left-10 h-72 w-72 rounded-full bg-white/5" />
        <div className="relative">
          <p className="font-display text-3xl leading-snug">Welcome to ClinicAI</p>
          <ul className="mt-8 space-y-4">
            {BENEFITS.map((benefit) => (
              <li key={benefit.text} className="flex items-center gap-3">
                <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-white/15">
                  <Icon name={benefit.icon} />
                </span>
                {benefit.text}
              </li>
            ))}
          </ul>
        </div>
        <div className="relative mt-10 flex -space-x-4">
          {[
            [1, 'MALE', 55],
            [3, 'FEMALE', 36],
            [10, 'MALE', 64],
            [9, 'FEMALE', 58],
          ].map(([seed, gender, age]) => (
            <DoctorAvatar key={seed} seed={seed} gender={gender} age={age} className="h-16 w-16 ring-4 ring-brand-600" />
          ))}
        </div>
      </aside>

      <section className="p-6 sm:p-10 lg:p-14">
        <h1 className="font-display text-3xl sm:text-4xl">{title}</h1>
        {subtitle && <p className="mt-2 text-muted">{subtitle}</p>}
        <div className="mt-8">{children}</div>
      </section>
    </div>
  )
}
