import { lazy, Suspense } from 'react'
import { Routes, Route, Navigate } from 'react-router-dom'
import { useAppSelector } from './store/hooks'
import MainLayout from './components/layout/MainLayout'
import LoadingSpinner from './components/ui/LoadingSpinner'

// Lazy loading de rutas
const LoginPage        = lazy(() => import('./pages/auth/LoginPage'))
const RegisterPage     = lazy(() => import('./pages/auth/RegisterPage'))
const OnboardingPage   = lazy(() => import('./pages/auth/OnboardingPage'))
const HomePage         = lazy(() => import('./pages/home/HomePage'))
const ProfilePage      = lazy(() => import('./pages/profile/ProfilePage'))
const MessagingPage    = lazy(() => import('./pages/messaging/MessagingPage'))
const JobsPage         = lazy(() => import('./pages/jobs/JobsPage'))
const SearchPage       = lazy(() => import('./pages/search/SearchPage'))
const NotificationsPage = lazy(() => import('./pages/notifications/NotificationsPage'))
const CompanyPage      = lazy(() => import('./pages/company/CompanyPage'))

function PrivateRoute({ children }: { children: React.ReactNode }) {
  const isAuthenticated = useAppSelector((s) => s.auth.isAuthenticated)
  return isAuthenticated ? <>{children}</> : <Navigate to="/login" replace />
}

function PublicRoute({ children }: { children: React.ReactNode }) {
  const isAuthenticated = useAppSelector((s) => s.auth.isAuthenticated)
  return isAuthenticated ? <Navigate to="/" replace /> : <>{children}</>
}

export default function App() {
  return (
    <Suspense fallback={<LoadingSpinner fullScreen />}>
      <Routes>
        {/* Rutas públicas */}
        <Route path="/login"      element={<PublicRoute><LoginPage /></PublicRoute>} />
        <Route path="/register"   element={<PublicRoute><RegisterPage /></PublicRoute>} />
        <Route path="/onboarding" element={<PrivateRoute><OnboardingPage /></PrivateRoute>} />

        {/* Rutas privadas con layout */}
        <Route element={<PrivateRoute><MainLayout /></PrivateRoute>}>
          <Route index                    element={<HomePage />} />
          <Route path="profile/:userId"   element={<ProfilePage />} />
          <Route path="messaging"         element={<MessagingPage />} />
          <Route path="jobs"              element={<JobsPage />} />
          <Route path="search"            element={<SearchPage />} />
          <Route path="notifications"     element={<NotificationsPage />} />
          <Route path="companies/:id"     element={<CompanyPage />} />
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Suspense>
  )
}
