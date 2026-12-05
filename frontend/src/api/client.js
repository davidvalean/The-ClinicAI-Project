import axios from 'axios'

// Base URL of the Spring Boot backend; override with VITE_API_URL in frontend/.env.local.
export const API_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080'

const TOKEN_KEY = 'clinicai.token'

export const tokenStorage = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
}

// Fired when the backend rejects our token (expired or invalid); AuthContext listens for it.
export const SESSION_EXPIRED_EVENT = 'clinicai:session-expired'

export const api = axios.create({
  baseURL: `${API_URL}/api`,
  headers: { 'Content-Type': 'application/json' },
  timeout: 30000,
})

// Adds "Authorization: Bearer <token>" to every request when the user is logged in.
api.interceptors.request.use((config) => {
  const token = tokenStorage.get()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// A 401 on a request that carried a token means the token is no longer valid:
// forget it and let the app log the user out. (A 401 from the login form itself has no token.)
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const sentToken = Boolean(error.config?.headers?.Authorization)
    if (error.response?.status === 401 && sentToken) {
      tokenStorage.clear()
      window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT))
    }
    return Promise.reject(error)
  },
)

// The backend always answers errors as { status, message }; this turns any error into a Romanian-friendly text.
export function errorMessage(error, fallback = 'A apărut o eroare. Încearcă din nou.') {
  if (error?.response?.data?.message) {
    return error.response.data.message
  }
  if (error?.code === 'ECONNABORTED') {
    return 'Serverul răspunde greu. Încearcă din nou în câteva momente.'
  }
  if (error?.request && !error.response) {
    return 'Nu ne putem conecta la server. Verifică dacă backend-ul este pornit.'
  }
  return fallback
}
