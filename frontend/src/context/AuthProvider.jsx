import { useCallback, useEffect, useMemo, useState } from 'react'
import { api, SESSION_EXPIRED_EVENT, tokenStorage } from '../api/client'
import { AuthContext } from './auth'

// Keeps track of who is logged in. The JWT lives in localStorage (see api/client.js);
// the user details (name, role, doctorId) come from GET /api/users/me.
export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  // true until we know whether a saved token is still valid, so protected pages do not flash the login page.
  const [loading, setLoading] = useState(() => Boolean(tokenStorage.get()))

  const loadCurrentUser = useCallback(async () => {
    const { data } = await api.get('/users/me')
    setUser(data)
    return data
  }, [])

  // On page load: if a token was saved earlier, check it and load the user.
  useEffect(() => {
    if (!tokenStorage.get()) {
      return undefined
    }
    // Ignore the answer if the component was unmounted meanwhile (React StrictMode mounts twice in dev).
    let cancelled = false
    api
      .get('/users/me')
      .then(({ data }) => !cancelled && setUser(data))
      .catch(() => {
        if (!cancelled) {
          tokenStorage.clear()
          setUser(null)
        }
      })
      .finally(() => !cancelled && setLoading(false))
    return () => {
      cancelled = true
    }
  }, [])

  // The Axios interceptor fires this when the backend rejects the token.
  useEffect(() => {
    const onExpired = () => setUser(null)
    window.addEventListener(SESSION_EXPIRED_EVENT, onExpired)
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, onExpired)
  }, [])

  const startSession = useCallback(
    async (token) => {
      tokenStorage.set(token)
      try {
        return await loadCurrentUser()
      } catch (error) {
        tokenStorage.clear()
        throw error
      }
    },
    [loadCurrentUser],
  )

  // POST /api/auth/login -> { token }. Returns the logged-in user.
  const login = useCallback(
    async (email, password) => {
      const { data } = await api.post('/auth/login', { email, password })
      return startSession(data.token)
    },
    [startSession],
  )

  // POST /api/auth/register -> { token }. New accounts are always patients.
  const register = useCallback(
    async (details) => {
      const { data } = await api.post('/auth/register', details)
      return startSession(data.token)
    },
    [startSession],
  )

  const logout = useCallback(() => {
    tokenStorage.clear()
    setUser(null)
  }, [])

  const value = useMemo(
    () => ({
      user,
      loading,
      isAuthenticated: Boolean(user),
      hasRole: (...roles) => Boolean(user && roles.includes(user.role)),
      login,
      register,
      logout,
      refreshUser: loadCurrentUser,
    }),
    [user, loading, login, register, logout, loadCurrentUser],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
