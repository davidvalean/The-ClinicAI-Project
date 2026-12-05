import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router'
import { errorMessage } from '../api/client'
import AuthLayout from '../components/AuthLayout'
import FormField from '../components/FormField'
import { Alert, Button } from '../components/ui'
import { homePathFor, useAuth } from '../context/auth'
import { normalizePhone, validateRegister } from '../utils/validation'

const EMPTY_FORM = { firstName: '', lastName: '', email: '', phone: '', password: '', confirmPassword: '' }

// Creates a patient account (POST /api/auth/register) and logs the new user in right away.
export default function RegisterPage() {
  const { user, register } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const redirectTo = location.state?.from

  const [form, setForm] = useState(EMPTY_FORM)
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
    const found = validateRegister(form)
    setErrors(found)
    setServerError('')
    if (Object.keys(found).length > 0) {
      return
    }

    setSubmitting(true)
    try {
      const created = await register({
        firstName: form.firstName.trim(),
        lastName: form.lastName.trim(),
        email: form.email.trim(),
        password: form.password,
        // The phone is optional; send nothing rather than an empty string.
        phone: form.phone.trim() ? normalizePhone(form.phone) : null,
      })
      navigate(redirectTo ?? homePathFor(created), { replace: true })
    } catch (error) {
      if (error.response?.status === 409) {
        setErrors({ email: 'Există deja un cont cu această adresă de email.' })
      } else {
        setServerError(errorMessage(error))
      }
      setSubmitting(false)
    }
  }

  return (
    <AuthLayout title="Creează cont" subtitle="Contul de pacient îți permite să faci programări și să folosești asistentul AI.">
      <form onSubmit={handleSubmit} noValidate className="space-y-5">
        {serverError && <Alert>{serverError}</Alert>}

        <div className="grid gap-5 sm:grid-cols-2">
          <FormField label="Prenume" autoComplete="given-name" value={form.firstName} onChange={update('firstName')} error={errors.firstName} />
          <FormField label="Nume" autoComplete="family-name" value={form.lastName} onChange={update('lastName')} error={errors.lastName} />
        </div>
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
          label="Telefon (opțional)"
          type="tel"
          autoComplete="tel"
          placeholder="0712345678"
          value={form.phone}
          onChange={update('phone')}
          error={errors.phone}
        />
        <div className="grid gap-5 sm:grid-cols-2">
          <FormField
            label="Parolă"
            type="password"
            autoComplete="new-password"
            hint="Cel puțin 8 caractere."
            value={form.password}
            onChange={update('password')}
            error={errors.password}
          />
          <FormField
            label="Confirmă parola"
            type="password"
            autoComplete="new-password"
            value={form.confirmPassword}
            onChange={update('confirmPassword')}
            error={errors.confirmPassword}
          />
        </div>

        <Button type="submit" loading={submitting} className="w-full py-3.5 text-base">
          Creează contul
        </Button>

        <p className="text-center text-sm text-muted">
          Ai deja cont?{' '}
          <Link to="/autentificare" state={location.state} className="font-semibold text-brand-600 hover:text-brand-700">
            Intră în cont
          </Link>
        </p>
      </form>
    </AuthLayout>
  )
}
