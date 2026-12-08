import { Link } from 'react-router'
import Icon from './Icon'
import Logo from './Logo'

const YEAR = new Date().getFullYear()

const COLUMNS = [
  {
    title: 'Patients',
    links: [
      { to: '/medici', label: 'Doctors' },
      { to: '/specialitati', label: 'Specialties' },
      { to: '/asistent', label: 'AI assistant' },
    ],
  },
  {
    title: 'Your account',
    links: [
      { to: '/autentificare', label: 'Sign in' },
      { to: '/inregistrare', label: 'Create account' },
      { to: '/programarile-mele', label: 'My appointments' },
    ],
  },
]

export default function Footer() {
  return (
    <footer className="mx-auto mt-16 w-full max-w-7xl px-3 pb-6 sm:px-6">
      <div className="rounded-[2rem] bg-ink px-6 py-12 text-white/80 sm:px-10">
        <div className="grid gap-10 md:grid-cols-[1.4fr_1fr_1fr_1.4fr]">
          <div className="[&_.text-ink]:text-white [&_.text-muted]:text-white/60">
            <Logo />
            <p className="mt-4 max-w-xs text-sm">
              Online booking with doctors from 8 specialties and an AI assistant that points you to the right specialist.
            </p>
          </div>

          {COLUMNS.map((column) => (
            <div key={column.title}>
              <h3 className="mb-4 font-semibold text-white">{column.title}</h3>
              <ul className="space-y-2 text-sm">
                {column.links.map((link) => (
                  <li key={link.to}>
                    <Link to={link.to} className="hover:text-white">
                      {link.label}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          ))}

          <div className="rounded-2xl bg-white/5 p-5 text-sm">
            <p className="flex items-center gap-2 font-semibold text-white">
              <Icon name="alert" className="h-5 w-5 text-brand-400" /> Medical emergency?
            </p>
            <p className="mt-2">
              Call <strong className="text-white">112</strong> immediately. The AI assistant points you to a specialty, but it does not
              diagnose and does not replace a medical consultation.
            </p>
          </div>
        </div>

        <div className="mt-10 flex flex-col justify-between gap-2 border-t border-white/10 pt-6 text-xs text-white/50 sm:flex-row">
          <p>© {YEAR} ClinicAI · University project, the data and the doctors are fictional.</p>
          <p>The doctor illustrations are generated, not real photos.</p>
        </div>
      </div>
    </footer>
  )
}
