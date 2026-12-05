import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router'
import { errorMessage } from '../api/client'
import AuthLayout from '../components/AuthLayout'
import FormField from '../components/FormField'
import { Alert, Button } from '../components/ui'
import { homePathFor, useAuth } from '../context/auth'
import { validateLogin } from '../utils/validation'

// Accounts created by the backend's DataSeeder; shown only while developing (npm run dev).
const TEST_ACCOUNTS = [
  { label: 'Pacient', email: 'pacient@clinic.ro', password: 'Pacient123!' },
  { label: 'Medic', email: 'andrei.popescu@clinic.ro', password: 'Doctor123!' },
  { label: 'Admin', email: 'admin@clinic.ro', password: 'Admin123!' },
]

export default function LoginPage() {
  const { user, login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  // ProtectedRoute sends the page the user wanted to open; go back there after login.
  const redirectTo = location.state?.from

  const [form, setForm] = useState({ email: '', password: '' })
  const [errors, setErrors] = useState({})
  const [serverError, setServerError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  if (user) {
    return <Navigate to={redirectTo ?? homePathFor(user)} replace />
  }

  const update = (field) => (event) => {
    setForm((current) => ({ ...current, [field]: event.target.value }))
    setErrors((current) => ({ ...current, [field]: undefined }))
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    const found = validateLogin(form)
    setErrors(found)
    setServerError('')
    if (Object.keys(found).length > 0) {
      return
    }

    setSubmitting(true)
    try {
      const loggedIn = await login(form.email.trim(), form.password)
      navigate(redirectTo ?? homePathFor(loggedIn), { replace: true })
    } catch (error) {
      setServerError(error.response?.status === 401 ? 'Email sau parolă greșită.' : errorMessage(error))
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout title="Intră în cont" subtitle="Folosește adresa de email și parola contului tău.">
      <form onSubmit={handleSubmit} noValidate className="space-y-5">
        {redirectTo && !serverError && <Alert type="info">Intră în cont ca să continui.</Alert>}
        {serverError && <Alert>{serverError}</Alert>}

        <FormField
          label="Email"
          type="email"
          autoComplete="email"
          placeholder="nume@exemplu.ro"
          value={form.email}
          onChange={update('email')}
          error={errors.email}
        />
        <FormField
          label="Parolă"
          type="password"
          autoComplete="current-password"
          value={form.password}
          onChange={update('password')}
          error={errors.password}
        />

        <Button type="submit" loading={submitting} className="w-full py-3.5 text-base">
          Intră în cont
        </Button>

        <p className="text-center text-sm text-muted">
          Nu ai cont?{' '}
          <Link to="/inregistrare" state={location.state} className="font-semibold text-brand-600 hover:text-brand-700">
            Creează un cont nou
          </Link>
        </p>
      </form>

      {import.meta.env.DEV && (
        <div className="mt-10 rounded-2xl bg-canvas p-4 text-sm">
          <p className="mb-2 font-semibold">Conturi de test (doar în dezvoltare)</p>
          <div className="flex flex-wrap gap-2">
            {TEST_ACCOUNTS.map((account) => (
              <button
                key={account.email}
                type="button"
                onClick={() => {
                  setForm({ email: account.email, password: account.password })
                  setErrors({})
                }}
                className="rounded-full bg-white px-3 py-1.5 ring-1 ring-black/10 hover:ring-brand-300"
              >
                {account.label}
              </button>
            ))}
          </div>
        </div>
      )}
    </AuthLayout>
  )
}
