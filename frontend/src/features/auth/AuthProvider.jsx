import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { changePasswordRequest, fetchSession, loginRequest, logoutRequest } from './authApi'
import { AuthContext } from './authContext'
import { subscribeAuthEvents } from './authEvents'
import { strings } from '../../lib/strings'

export function AuthProvider({ children }) {
  const queryClient = useQueryClient()
  const [status, setStatus] = useState('loading')
  const [session, setSession] = useState(null)
  const [probeError, setProbeError] = useState(null)
  const [notice, setNotice] = useState(null)
  const [signedOut, setSignedOut] = useState(false)
  const probeSequence = useRef(0)

  const refreshSession = useCallback(async () => {
    const sequence = ++probeSequence.current
    setStatus('loading')
    setProbeError(null)
    try {
      const data = await fetchSession()
      if (sequence !== probeSequence.current) return
      setSession(data)
      setStatus('authenticated')
      setSignedOut(false)
    } catch (error) {
      if (sequence !== probeSequence.current) return
      if (error.status === 401) {
        setSession(null)
        setStatus('anonymous')
      } else {
        setProbeError(error)
        setStatus('error')
      }
    }
  }, [])

  useEffect(() => {
    const sequence = ++probeSequence.current
    let cancelled = false
    fetchSession()
      .then((data) => {
        if (cancelled || sequence !== probeSequence.current) return
        setSession(data)
        setStatus('authenticated')
        setSignedOut(false)
      })
      .catch((error) => {
        if (cancelled || sequence !== probeSequence.current) return
        if (error.status === 401) {
          setSession(null)
          setStatus('anonymous')
        } else {
          setProbeError(error)
          setStatus('error')
        }
      })
    return () => {
      cancelled = true
    }
  }, [])

  useEffect(() => {
    return subscribeAuthEvents((event) => {
      if (event.type === 'UNAUTHORIZED') {
        queryClient.clear()
        setSession(null)
        setStatus('anonymous')
        setSignedOut(false)
        setNotice({ tone: 'info', message: strings.auth.sessionExpired })
      } else if (event.type === 'PASSWORD_CHANGE_REQUIRED') {
        setSession((current) => (current ? { ...current, mustChangePassword: true } : current))
      } else if (event.type === 'FORBIDDEN') {
        setNotice({
          tone: 'error',
          message:
            event.code === 'CSRF_INVALID'
              ? strings.auth.securityTokenExpired
              : strings.auth.accessDenied,
        })
      }
    })
  }, [queryClient])

  const login = useCallback(
    async (username, password) => {
      const data = await loginRequest(username, password)
      queryClient.clear()
      setSession(data)
      setStatus('authenticated')
      setProbeError(null)
      setNotice(null)
      setSignedOut(false)
      return data
    },
    [queryClient],
  )

  const clearSession = useCallback(
    (options = {}) => {
      queryClient.clear()
      setSession(null)
      setStatus('anonymous')
      setNotice(null)
      setSignedOut(Boolean(options.signedOut))
    },
    [queryClient],
  )

  const logout = useCallback(() => logoutRequest(), [])
  const changePassword = useCallback(
    (currentPassword, newPassword) => changePasswordRequest(currentPassword, newPassword),
    [],
  )

  const dismissNotice = useCallback(() => setNotice(null), [])

  const value = useMemo(
    () => ({
      status,
      session,
      probeError,
      notice,
      signedOut,
      login,
      logout,
      changePassword,
      clearSession,
      refreshSession,
      dismissNotice,
    }),
    [
      status,
      session,
      probeError,
      notice,
      signedOut,
      login,
      logout,
      changePassword,
      clearSession,
      refreshSession,
      dismissNotice,
    ],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
