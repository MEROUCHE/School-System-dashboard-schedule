import { AlertCircle, CheckCircle, Info, LoaderCircle, X } from 'lucide-react'
import { Button } from '../../components/common/Button'
import { strings } from '../../lib/strings'
import './auth.css'

const alertIcons = {
  error: AlertCircle,
  info: Info,
  success: CheckCircle,
}

export function AuthLayout({ title, subtitle, children }) {
  return (
    <div className="auth-page">
      <main className="auth-container">
        <div className="auth-brand">
          <span className="auth-brand-mark" aria-hidden="true">
            L
          </span>
          <span className="auth-brand-name">{strings.appName}</span>
        </div>
        <section className="auth-card" aria-labelledby="auth-title">
          <header className="auth-card-header">
            <h1 className="auth-title" id="auth-title">
              {title}
            </h1>
            {subtitle ? <p className="auth-subtitle">{subtitle}</p> : null}
          </header>
          {children}
        </section>
        <p className="auth-footnote">{strings.appTagline}</p>
      </main>
    </div>
  )
}

export function AuthAlert({ tone = 'error', children, onDismiss }) {
  const Icon = alertIcons[tone] || Info
  return (
    <div className={`auth-alert auth-alert-${tone}`} role={tone === 'error' ? 'alert' : 'status'}>
      <Icon className="auth-alert-icon" size={18} aria-hidden="true" />
      <div className="auth-alert-body">{children}</div>
      {onDismiss ? (
        <button
          type="button"
          className="auth-alert-dismiss"
          onClick={onDismiss}
          aria-label={strings.common.dismissNotification}
        >
          <X size={16} aria-hidden="true" />
        </button>
      ) : null}
    </div>
  )
}

export function AuthLoading({ message = strings.auth.checkingSession }) {
  return (
    <div className="auth-page">
      <main className="auth-container">
        <div className="auth-card auth-status" role="status" aria-live="polite">
          <LoaderCircle className="auth-spinner" size={28} aria-hidden="true" />
          <p className="auth-status-text">{message}</p>
        </div>
      </main>
    </div>
  )
}

export function AuthProbeError({ error, onRetry }) {
  const detail = error?.detail && error.status !== 0 ? error.detail : strings.auth.probeErrorDetail
  return (
    <AuthLayout title={strings.auth.probeErrorTitle} subtitle={detail}>
      <AuthAlert tone="error">{strings.auth.serviceUnavailable}</AuthAlert>
      <div className="auth-actions">
        <Button variant="primary" onClick={onRetry}>
          {strings.auth.retry}
        </Button>
      </div>
    </AuthLayout>
  )
}
