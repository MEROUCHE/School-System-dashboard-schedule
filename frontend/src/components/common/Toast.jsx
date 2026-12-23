import { useEffect } from 'react'
import { CheckCircle, AlertCircle, Info, X } from 'lucide-react'
import { strings } from '../../lib/strings'
import './Toast.css'

const icons = {
  success: CheckCircle,
  error: AlertCircle,
  info: Info,
}

export function ToastViewport({ toasts, onDismiss }) {
  return (
    <div className="toast-viewport" aria-label={strings.common.notifications} aria-live="polite">
      {toasts.map((toast) => {
        const Icon = icons[toast.tone] || Info
        return <ToastItem key={toast.id} toast={toast} Icon={Icon} onDismiss={onDismiss} />
      })}
    </div>
  )
}

function ToastItem({ toast, Icon, onDismiss }) {
  useEffect(() => {
    const t = setTimeout(() => onDismiss(toast.id), toast.duration || 4000)
    return () => clearTimeout(t)
  }, [toast, onDismiss])

  return (
    <div className={`toast toast-${toast.tone || 'info'}`} role="status">
      <Icon size={18} className="toast-icon" aria-hidden="true" />
      <p className="toast-message">{toast.message}</p>
      <button
        type="button"
        className="toast-close"
        onClick={() => onDismiss(toast.id)}
        aria-label={strings.common.dismissNotification}
      >
        <X size={16} aria-hidden="true" />
      </button>
    </div>
  )
}
