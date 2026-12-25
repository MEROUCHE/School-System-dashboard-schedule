import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { AuthLoading, AuthProbeError } from './AuthLayout'
import { locationPath } from './authNavigation'
import { useAuth } from './authContext'

export function RequireAuth() {
  const location = useLocation()
  const { status, session, signedOut, probeError, refreshSession } = useAuth()

  if (status === 'loading') return <AuthLoading />
  if (status === 'error') {
    return <AuthProbeError error={probeError} onRetry={refreshSession} />
  }

  const from = locationPath(location)
  if (!session) {
    if (signedOut) return <Navigate to="/login" replace />
    return <Navigate to="/login" replace state={{ from }} />
  }
  if (session.mustChangePassword && location.pathname !== '/change-password') {
    return <Navigate to="/change-password" replace state={{ from }} />
  }
  return <Outlet />
}
