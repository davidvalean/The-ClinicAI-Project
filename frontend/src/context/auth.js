import { createContext, useContext } from 'react'

// The value is provided by <AuthProvider> in AuthProvider.jsx.
export const AuthContext = createContext(null)

// Usage: const { user, isAuthenticated, login, logout } = useAuth()
export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used inside <AuthProvider>')
  }
  return context
}

// Where each role lands after login.
export function homePathFor(user) {
  switch (user?.role) {
    case 'DOCTOR':
      return '/panou-doctor'
    case 'ADMIN':
      return '/admin'
    case 'PATIENT':
      return '/programarile-mele'
    default:
      return '/'
  }
}
