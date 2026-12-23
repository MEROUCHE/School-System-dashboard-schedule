import { AlertCircle } from 'lucide-react'
import { Button } from './Button'
import { strings } from '../../lib/strings'
import './InlineError.css'

export function InlineError({ title, detail, onRetry }) {
  return (
    <div className="inline-error" role="alert">
      <AlertCircle size={18} className="inline-error-icon" aria-hidden="true" />
      <div className="inline-error-body">
        <p className="inline-error-title">{title || strings.state.errorTitle}</p>
        {detail ? <p className="inline-error-detail">{detail}</p> : null}
      </div>
      {onRetry ? (
        <Button variant="secondary" size="sm" onClick={onRetry} className="inline-error-action">
          {strings.actions.retry}
        </Button>
      ) : null}
    </div>
  )
}
