import { Route, Routes } from 'react-router'
import Layout from './components/Layout'
import ProtectedRoute from './components/ProtectedRoute'
import AdminPage from './pages/AdminPage'
import AiChatPage from './pages/AiChatPage'
import BookingPage from './pages/BookingPage'
import DoctorPanelPage from './pages/DoctorPanelPage'
import DoctorProfilePage from './pages/DoctorProfilePage'
import DoctorsPage from './pages/DoctorsPage'
import HomePage from './pages/HomePage'
import LoginPage from './pages/LoginPage'
import MyAppointmentsPage from './pages/MyAppointmentsPage'
import NotFoundPage from './pages/NotFoundPage'
import RegisterPage from './pages/RegisterPage'
import SpecialtiesPage from './pages/SpecialtiesPage'

// All the routes of the site. Each page lives in its own file in src/pages/, so a new feature
// replaces its page file and does not need to change this list.
export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        {/* public */}
        <Route index element={<HomePage />} />
        <Route path="medici" element={<DoctorsPage />} />
        <Route path="medici/:id" element={<DoctorProfilePage />} />
        <Route path="specialitati" element={<SpecialtiesPage />} />
        <Route path="autentificare" element={<LoginPage />} />
        <Route path="inregistrare" element={<RegisterPage />} />

        {/* patient */}
        <Route
          path="medici/:id/programare"
          element={
            <ProtectedRoute roles={['PATIENT']}>
              <BookingPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="programarile-mele"
          element={
            <ProtectedRoute roles={['PATIENT']}>
              <MyAppointmentsPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="asistent"
          element={
            <ProtectedRoute roles={['PATIENT']}>
              <AiChatPage />
            </ProtectedRoute>
          }
        />

        {/* doctor and admin */}
        <Route
          path="panou-doctor"
          element={
            <ProtectedRoute roles={['DOCTOR']}>
              <DoctorPanelPage />
            </ProtectedRoute>
          }
        />
        <Route
          path="admin"
          element={
            <ProtectedRoute roles={['ADMIN']}>
              <AdminPage />
            </ProtectedRoute>
          }
        />

        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
