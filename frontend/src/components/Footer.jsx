import { Link } from 'react-router'
import Icon from './Icon'
import Logo from './Logo'

const YEAR = new Date().getFullYear()

const COLUMNS = [
  {
    title: 'Pacienți',
    links: [
      { to: '/medici', label: 'Medici' },
      { to: '/specialitati', label: 'Specialități' },
      { to: '/asistent', label: 'Asistent AI' },
    ],
  },
  {
    title: 'Contul tău',
    links: [
      { to: '/autentificare', label: 'Intră în cont' },
      { to: '/inregistrare', label: 'Creează cont' },
      { to: '/programarile-mele', label: 'Programările mele' },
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
              Programări online la medici din 8 specialități și un asistent AI care te îndrumă spre specialistul potrivit.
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
              <Icon name="alert" className="h-5 w-5 text-brand-400" /> Urgență medicală?
            </p>
            <p className="mt-2">
              Sună imediat la <strong className="text-white">112</strong>. Asistentul AI te orientează spre o specialitate, dar nu pune
              diagnostice și nu înlocuiește consultul medical.
            </p>
          </div>
        </div>

        <div className="mt-10 flex flex-col justify-between gap-2 border-t border-white/10 pt-6 text-xs text-white/50 sm:flex-row">
          <p>© {YEAR} ClinicAI · Proiect universitar, datele și medicii sunt fictivi.</p>
          <p>Ilustrațiile medicilor sunt generate, nu fotografii reale.</p>
        </div>
      </div>
    </footer>
  )
}
