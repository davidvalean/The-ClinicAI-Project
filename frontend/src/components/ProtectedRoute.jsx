import { Navigate, useLocation } from 'react-router'
import { useAuth } from '../context/auth'
import { ButtonLink, EmptyState, LoadingBlock } from './ui'

// Wraps pages that need a logged-in user, optionally with one of the given roles.
// Usage: <ProtectedRoute roles={['PATIENT']}><MyAppointmentsPage /></ProtectedRoute>
export default function ProtectedRoute({ roles, children }) {
  const { user, loading } = useAuth()
  const location = useLocation()

  if (loading) {
    return <LoadingBlock />
  }

  if (!user) {
    // After login, the login page sends the user back here.
    return <Navigate to="/autentificare" replace state={{ from: location.pathname + location.search }} />
  }

  if (roles && !roles.includes(user.role)) {
    return (
      <EmptyState icon="shield" title="Nu ai acces la această pagină" action={<ButtonLink to="/">Înapoi la pagina principală</ButtonLink>}>
        Pagina este disponibilă doar pentru alte tipuri de cont.
      </EmptyState>
    )
  }

  return children
}
