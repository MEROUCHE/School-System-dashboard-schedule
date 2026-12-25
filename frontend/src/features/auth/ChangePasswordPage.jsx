import { useRef, useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { Button } from '../../components/common/Button'
import { Field } from '../../components/common/Field'
import { strings } from '../../lib/strings'
import { AuthAlert, AuthLayout, AuthLoading, AuthProbeError } from './AuthLayout'
import { safeReturnTo } from './authNavigation'
import { useAuth } from './authContext'
import { passwordPolicyIssue } from './passwordPolicy'

function policyMessage(issue) {
  switch (issue) {
    case 'required':
      return strings.auth.newPasswordRequired
    case 'length':
      return strings.auth.passwordLengthIssue
    case 'whitespace':
      return strings.auth.passwordWhitespaceIssue
    case 'composition':
      return strings.auth.passwordCompositionIssue
    case 'username':
      return strings.auth.passwordContainsUsernameIssue
    default:
      return strings.auth.newPasswordWeak
  }
}

function changePasswordError(error) {
  if (!error) return null
  switch (error.code) {
    case 'INVALID_CURRENT_PASSWORD':
      return { field: 'currentPassword', message: strings.auth.invalidCurrentPassword }
    case 'WEAK_PASSWORD':
      return {
        field: 'newPassword',
        message: error.detail || strings.auth.newPasswordWeak,
      }
    case 'PASSWORD_REUSE':
      return { field: 'newPassword', message: strings.auth.passwordReuse }
    case 'CSRF_INVALID':
      return { form: strings.auth.securityTokenExpired }
    case 'INVALID_REQUEST':
      return { form: error.detail || strings.auth.passwordChangeFailed }
    default:
      if (error.status === 0 || error.status >= 500) {
        return { form: strings.auth.serviceUnavailable }
      }
      return { form: error.detail || strings.auth.passwordChangeFailed }
  }
}

export function ChangePasswordPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const {
    status,
    session,
    signedOut,
    probeError,
    changePassword,
    clearSession,
    logout,
    refreshSession,
  } = useAuth()
  const returnTo = safeReturnTo(location.state?.from)
  const [passwordChanged, setPasswordChanged] = useState(false)
  const [values, setValues] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  })
  const [fieldErrors, setFieldErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [loggingOut, setLoggingOut] = useState(false)
  const currentPasswordRef = useRef(null)
  const newPasswordRef = useRef(null)
  const confirmPasswordRef = useRef(null)

  function handleChange(event) {
    const { name, value } = event.target
    setValues((current) => ({ ...current, [name]: value }))
    if (fieldErrors[name]) {
      setFieldErrors((current) => ({ ...current, [name]: '' }))
    }
    if (formError) setFormError('')
  }

  function focusField(field) {
    const refs = {
      currentPassword: currentPasswordRef,
      newPassword: newPasswordRef,
      confirmPassword: confirmPasswordRef,
    }
    window.requestAnimationFrame(() => refs[field]?.current?.focus())
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (!session) return

    const errors = {}
    if (!values.currentPassword) {
      errors.currentPassword = strings.auth.currentPasswordRequired
    }
    const policyIssue = passwordPolicyIssue(session.username, values.newPassword)
    if (policyIssue) errors.newPassword = policyMessage(policyIssue)
    if (!values.confirmPassword) {
      errors.confirmPassword = strings.auth.confirmPasswordRequired
    } else if (values.confirmPassword !== values.newPassword) {
      errors.confirmPassword = strings.auth.passwordsDoNotMatch
    }

    setFieldErrors(errors)
    if (Object.keys(errors).length > 0) {
      focusField(
        errors.currentPassword
          ? 'currentPassword'
          : errors.newPassword
            ? 'newPassword'
            : 'confirmPassword',
      )
      return
    }

    setSubmitting(true)
    setFormError('')
    try {
      await changePassword(values.currentPassword, values.newPassword)
      setPasswordChanged(true)
      clearSession()
      navigate('/login', {
        replace: true,
        state: { notice: strings.auth.passwordChanged, from: returnTo },
      })
    } catch (error) {
      setSubmitting(false)
      const mapped = changePasswordError(error)
      if (mapped?.field) {
        setFieldErrors({ [mapped.field]: mapped.message })
        focusField(mapped.field)
      } else if (mapped?.form) {
        setFormError(mapped.form)
      }
    }
  }

  async function handleLogout() {
    setLoggingOut(true)
    setFormError('')
    try {
      await logout()
      clearSession({ signedOut: true })
      navigate('/login', { replace: true })
    } catch (error) {
      setLoggingOut(false)
      if (error?.status === 401) {
        navigate('/login', { replace: true })
        return
      }
      setFormError(
        error?.status === 0 ? strings.auth.serviceUnavailable : strings.auth.logoutFailed,
      )
    }
  }

  if (status === 'loading') return <AuthLoading />
  if (status === 'error') {
    return <AuthProbeError error={probeError} onRetry={refreshSession} />
  }
  if (!session) {
    if (passwordChanged || signedOut) return null
    return <Navigate to="/login" replace state={{ from: returnTo }} />
  }
  if (!session.mustChangePassword) {
    return <Navigate to={returnTo} replace />
  }

  const busy = submitting || loggingOut

  return (
    <AuthLayout
      title={strings.auth.changePasswordTitle}
      subtitle={strings.auth.changePasswordSubtitle}
    >
      <form className="auth-form" onSubmit={handleSubmit} noValidate aria-busy={submitting}>
        {formError ? <AuthAlert tone="error">{formError}</AuthAlert> : null}

        <Field
          label={strings.auth.currentPassword}
          htmlFor="change-current-password"
          error={fieldErrors.currentPassword}
          required
        >
          {({ describedBy }) => (
            <input
              ref={currentPasswordRef}
              id="change-current-password"
              name="currentPassword"
              type="password"
              className="input"
              autoComplete="current-password"
              value={values.currentPassword}
              onChange={handleChange}
              disabled={busy}
              required
              aria-describedby={describedBy || undefined}
              aria-invalid={fieldErrors.currentPassword ? 'true' : undefined}
              autoFocus
            />
          )}
        </Field>

        <Field
          label={strings.auth.newPassword}
          htmlFor="change-new-password"
          hint={strings.auth.passwordHint}
          error={fieldErrors.newPassword}
          required
        >
          {({ describedBy }) => (
            <input
              ref={newPasswordRef}
              id="change-new-password"
              name="newPassword"
              type="password"
              className="input"
              autoComplete="new-password"
              value={values.newPassword}
              onChange={handleChange}
              disabled={busy}
              required
              aria-describedby={describedBy || undefined}
              aria-invalid={fieldErrors.newPassword ? 'true' : undefined}
            />
          )}
        </Field>

        <Field
          label={strings.auth.confirmPassword}
          htmlFor="change-confirm-password"
          error={fieldErrors.confirmPassword}
          required
        >
          {({ describedBy }) => (
            <input
              ref={confirmPasswordRef}
              id="change-confirm-password"
              name="confirmPassword"
              type="password"
              className="input"
              autoComplete="new-password"
              value={values.confirmPassword}
              onChange={handleChange}
              disabled={busy}
              required
              aria-describedby={describedBy || undefined}
              aria-invalid={fieldErrors.confirmPassword ? 'true' : undefined}
            />
          )}
        </Field>

        <div className="auth-actions">
          <Button type="submit" variant="primary" disabled={busy}>
            {submitting ? strings.auth.changingPassword : strings.auth.changePassword}
          </Button>
          <Button type="button" variant="secondary" onClick={handleLogout} disabled={busy}>
            {loggingOut ? strings.auth.loggingOut : strings.auth.logout}
          </Button>
        </div>
      </form>
    </AuthLayout>
  )
}
