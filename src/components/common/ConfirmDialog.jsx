import { Button } from './Button'
import { FormDialog } from './FormDialog'
import { strings } from '../../lib/strings'
import './ConfirmDialog.css'

export function ConfirmDialog({
  open,
  onOpenChange,
  title,
  body,
  confirmLabel = strings.actions.delete,
  onConfirm,
  busy,
  error,
}) {
  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={title}
      size="sm"
      footer={
        <>
          <Button variant="secondary" onClick={() => onOpenChange(false)} disabled={busy}>
            {strings.actions.cancel}
          </Button>
          <Button variant="danger" onClick={onConfirm} disabled={busy}>
            {busy ? strings.common.deleting : confirmLabel}
          </Button>
        </>
      }
    >
      <p className="confirm-body">{body}</p>
      {error ? (
        <p className="confirm-error" role="alert">
          {error}
        </p>
      ) : null}
    </FormDialog>
  )
}
