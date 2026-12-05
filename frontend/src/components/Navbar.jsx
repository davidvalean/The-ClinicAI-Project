import { useState } from 'react'
import { Link, NavLink, useNavigate } from 'react-router'
import { homePathFor, useAuth } from '../context/auth'
import Icon from './Icon'
import Logo from './Logo'

const ROLE_LINKS = {
  PATIENT: { to: '/programarile-mele', label: 'My appointments' },
  DOCTOR: { to: '/panou-doctor', label: 'Doctor panel' },
  ADMIN: { to: '/admin', label: 'Administration' },
}

const ROLE_NAMES = { PATIENT: 'Patient', DOCTOR: 'Doctor', ADMIN: 'Administrator' }

function mainLinks(user) {
  const links = [
    { to: '/medici', label: 'Doctors' },
    { to: '/specialitati', label: 'Specialties' },
    { to: '/asistent', label: 'AI assistant' },
  ]
  if (user && ROLE_LINKS[user.role]) {
    links.push(ROLE_LINKS[user.role])
  }
  return links
}

function navLinkClass({ isActive }) {
  return `relative px-1 py-2 text-[17px] font-medium transition hover:text-brand-600 ${
    isActive ? 'text-brand-600 after:absolute after:inset-x-1 after:-bottom-0.5 after:h-0.5 after:rounded-full after:bg-brand-600' : 'text-ink'
  }`
}

function AccountMenu() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)

  if (!user) {
    return (
      <Link to="/autentificare" className="flex items-center gap-2 text-[15px] text-ink hover:text-brand-600">
        <Icon name="user" className="h-5 w-5 text-brand-600" />
        Sign in
      </Link>
    )
  }

  return (
    <div className="relative">
      <button
        type="button"
        onClick={() => setOpen((value) => !value)}
        className="flex items-center gap-2 rounded-full py-1 pr-3 pl-1 text-[15px] hover:bg-black/5"
        aria-expanded={open}
      >
        <span className="grid h-8 w-8 place-items-center rounded-full bg-brand-600 text-sm font-semibold text-white">
          {user.firstName?.[0]}
          {user.lastName?.[0]}
        </span>
        <span className="hidden max-w-36 truncate lg:block">{user.firstName}</span>
      </button>
      {open && (
        <>
          <button type="button" className="fixed inset-0 z-10 cursor-default" aria-label="Close menu" onClick={() => setOpen(false)} />
          <div className="absolute right-0 z-20 mt-2 w-60 rounded-2xl bg-white p-2 shadow-lg ring-1 ring-black/5">
            <div className="px-3 py-2">
              <p className="truncate font-semibold">
                {user.firstName} {user.lastName}
              </p>
              <p className="truncate text-xs text-muted">
                {ROLE_NAMES[user.role]} · {user.email}
              </p>
            </div>
            <Link
              to={homePathFor(user)}
              onClick={() => setOpen(false)}
              className="flex items-center gap-2 rounded-xl px-3 py-2 text-sm hover:bg-black/5"
            >
              <Icon name="calendar" className="h-4 w-4" /> {ROLE_LINKS[user.role]?.label ?? 'My account'}
            </Link>
            <button
              type="button"
              onClick={() => {
                setOpen(false)
                logout()
                navigate('/')
              }}
              className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-sm text-brand-700 hover:bg-brand-50"
            >
              <Icon name="logout" className="h-4 w-4" /> Sign out
            </button>
          </div>
        </>
      )}
    </div>
  )
}

export default function Navbar() {
  const { user } = useAuth()
  const [mobileOpen, setMobileOpen] = useState(false)
  const links = mainLinks(user)

  return (
    <header className="mx-auto w-full max-w-7xl px-3 pt-3 sm:px-6 sm:pt-6">
      <div className="rounded-[2rem] bg-white px-5 shadow-sm ring-1 ring-black/5 sm:px-10">
        <div className="flex items-center justify-between gap-4 py-5">
          <Logo />

          <div className="hidden items-center gap-7 md:flex">
            <span className="hidden items-center gap-2 text-[15px] text-muted xl:flex">
              <span className="h-2 w-2 rounded-full bg-emerald-500" />
              Open: Mon-Fri 08:00-20:00
            </span>
            <Link to="/medici" className="flex items-center gap-2 text-[15px] hover:text-brand-600">
              <Icon name="plus" className="h-5 w-5 text-brand-600" />
              Book an appointment
            </Link>
            <Link to="/asistent" className="flex items-center gap-2 text-[15px] hover:text-brand-600">
              <Icon name="sparkle" className="h-5 w-5 text-brand-600" />
              Ask the assistant
            </Link>
            <AccountMenu />
          </div>

          <button
            type="button"
            className="rounded-full p-2 hover:bg-black/5 md:hidden"
            onClick={() => setMobileOpen((value) => !value)}
            aria-label={mobileOpen ? 'Close menu' : 'Open menu'}
            aria-expanded={mobileOpen}
          >
            <Icon name={mobileOpen ? 'close' : 'menu'} className="h-6 w-6" />
          </button>
        </div>

        <nav className="hidden justify-center gap-10 border-t border-black/5 py-4 md:flex" aria-label="Main navigation">
          {links.map((link) => (
            <NavLink key={link.to} to={link.to} className={navLinkClass}>
              {link.label}
            </NavLink>
          ))}
        </nav>

        {mobileOpen && (
          <nav className="flex flex-col gap-1 border-t border-black/5 py-4 md:hidden" aria-label="Main navigation">
            {links.map((link) => (
              <NavLink key={link.to} to={link.to} onClick={() => setMobileOpen(false)} className={({ isActive }) => `rounded-xl px-3 py-2.5 ${isActive ? 'bg-brand-50 text-brand-700' : ''}`}>
                {link.label}
              </NavLink>
            ))}
            <div className="mt-2 border-t border-black/5 px-3 pt-4" onClick={() => setMobileOpen(false)}>
              <AccountMenu />
            </div>
          </nav>
        )}
      </div>
    </header>
  )
}
