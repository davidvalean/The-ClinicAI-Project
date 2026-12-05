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
      <EmptyState icon="shield" title="You do not have access to this page" action={<ButtonLink to="/">Back to the home page</ButtonLink>}>
        This page is only available for other account types.
      </EmptyState>
    )
  }

  return children
}
