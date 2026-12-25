import { useRef, useState } from 'react'
import { Navigate, useLocation } from 'react-router-dom'
import { Button } from '../../components/common/Button'
import { Field } from '../../components/common/Field'
import { strings } from '../../lib/strings'
import { AuthAlert, AuthLayout, AuthLoading, AuthProbeError } from './AuthLayout'
import { safeReturnTo } from './authNavigation'
import { useAuth } from './authContext'

function loginErrorMessage(error) {
  if (!error) return strings.auth.loginError
  if (error.status === 0) return strings.auth.serviceUnavailable
  if (error.code === 'ACCOUNT_LOCKED') return strings.auth.accountLocked
  if (error.code === 'INVALID_CREDENTIALS' || error.status === 401) {
    return strings.auth.invalidCredentials
  }
  if (error.code === 'CSRF_INVALID') return strings.auth.securityTokenExpired
  if (error.status >= 500) return strings.auth.serviceUnavailable
  return error.detail || strings.auth.loginError
}

export function LoginPage() {
  const location = useLocation()
  const { status, session, probeError, notice, login, refreshSession, dismissNotice } = useAuth()
  const [values, setValues] = useState({ username: '', password: '' })
  const [fieldErrors, setFieldErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const passwordRef = useRef(null)

  const returnTo = safeReturnTo(location.state?.from)
  const successNotice = location.state?.notice

  function handleChange(event) {
    const { name, value } = event.target
    setValues((current) => ({ ...current, [name]: value }))
    if (fieldErrors[name]) {
      setFieldErrors((current) => ({ ...current, [name]: '' }))
    }
    if (formError) setFormError('')
  }

  async function handleSubmit(event) {
    event.preventDefault()
    const username = values.username.trim()
    const errors = {}
    if (!username) errors.username = strings.auth.usernameRequired
    if (!values.password) errors.password = strings.auth.passwordRequired
    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) return

    setSubmitting(true)
    setFormError('')
    try {
      await login(username, values.password)
    } catch (error) {
      setSubmitting(false)
      if (
        error.status === 401 ||
        error.code === 'INVALID_CREDENTIALS' ||
        error.code === 'ACCOUNT_LOCKED'
      ) {
        setValues((current) => ({ ...current, password: '' }))
        window.requestAnimationFrame(() => passwordRef.current?.focus())
      }
      setFormError(loginErrorMessage(error))
    }
  }

  if (status === 'loading') return <AuthLoading />
  if (status === 'error') {
    return <AuthProbeError error={probeError} onRetry={refreshSession} />
  }
  if (status === 'authenticated' && session) {
    if (session.mustChangePassword) {
      return <Navigate to="/change-password" replace state={{ from: returnTo }} />
    }
    return <Navigate to={returnTo} replace />
  }

  const shownNotice = successNotice
    ? { tone: 'success', message: successNotice, fromNavigation: true }
    : notice

  return (
    <AuthLayout title={strings.auth.loginTitle} subtitle={strings.auth.loginSubtitle}>
      <form className="auth-form" onSubmit={handleSubmit} noValidate aria-busy={submitting}>
        {formError ? (
          <AuthAlert tone="error">{formError}</AuthAlert>
        ) : shownNotice ? (
          <AuthAlert
            tone={shownNotice.tone}
            onDismiss={shownNotice.fromNavigation ? undefined : dismissNotice}
          >
            {shownNotice.message}
          </AuthAlert>
        ) : null}

        <Field
          label={strings.auth.username}
          htmlFor="login-username"
          error={fieldErrors.username}
          required
        >
          {({ describedBy }) => (
            <input
              id="login-username"
              name="username"
              type="text"
              className="input"
              autoComplete="username"
              autoCapitalize="none"
              spellCheck={false}
              value={values.username}
              onChange={handleChange}
              disabled={submitting}
              required
              aria-describedby={describedBy || undefined}
              aria-invalid={fieldErrors.username ? 'true' : undefined}
              autoFocus
            />
          )}
        </Field>

        <Field
          label={strings.auth.password}
          htmlFor="login-password"
          error={fieldErrors.password}
          required
        >
          {({ describedBy }) => (
            <input
              ref={passwordRef}
              id="login-password"
              name="password"
              type="password"
              className="input"
              autoComplete="current-password"
              value={values.password}
              onChange={handleChange}
              disabled={submitting}
              required
              aria-describedby={describedBy || undefined}
              aria-invalid={fieldErrors.password ? 'true' : undefined}
            />
          )}
        </Field>

        <Button type="submit" variant="primary" className="auth-submit" disabled={submitting}>
          {submitting ? strings.auth.signingIn : strings.auth.signIn}
        </Button>
      </form>
    </AuthLayout>
  )
}
