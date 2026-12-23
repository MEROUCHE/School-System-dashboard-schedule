import { useState } from 'react'
import { Pencil, Plus, Trash2 } from 'lucide-react'
import { PageHeader } from '../../components/layout/PageHeader'
import { Button } from '../../components/common/Button'
import { DataTable } from '../../components/common/DataTable'
import { EmptyState } from '../../components/common/EmptyState'
import { InlineError } from '../../components/common/InlineError'
import { SkeletonLines } from '../../components/common/Skeleton'
import { FormDialog } from '../../components/common/FormDialog'
import { ConfirmDialog } from '../../components/common/ConfirmDialog'
import { ToastViewport } from '../../components/common/Toast'
import { errorDetail } from '../../lib/errors'
import { strings } from '../../lib/strings'
import { useCrudList, useCrudMutations } from './useCrud'
import './CrudManager.css'

function emptyValues(fields) {
  const out = {}
  for (const field of fields) out[field.name] = field.defaultValue ?? ''
  return out
}

function valuesFromRow(fields, row) {
  const out = {}
  for (const field of fields) {
    const raw = row?.[field.name]
    out[field.name] = raw ?? field.defaultValue ?? ''
  }
  return out
}

export function CrudManager({
  resource,
  queryKey,
  title,
  summary,
  addLabel,
  editLabel,
  columns,
  fields,
  toPayload,
  emptyTitle,
  emptyHint,
  deleteTitle = strings.form.deleteConfirmTitle,
  deleteBody = strings.form.deleteConfirmBody,
  extraInvalidate,
}) {
  const [dialogOpen, setDialogOpen] = useState(false)
  const [editing, setEditing] = useState(null)
  const [values, setValues] = useState(() => emptyValues(fields))
  const [fieldErrors, setFieldErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [confirmRow, setConfirmRow] = useState(null)
  const [confirmError, setConfirmError] = useState('')
  const [toasts, setToasts] = useState([])

  const list = useCrudList(queryKey, resource.list)
  const { create, update, remove } = useCrudMutations({
    key: queryKey,
    api: resource,
    extraInvalidate,
  })

  const notify = (message, tone = 'success') =>
    setToasts((t) => [...t, { id: Date.now() + Math.random(), tone, message }])
  const dismiss = (id) => setToasts((t) => t.filter((x) => x.id !== id))

  function openCreate() {
    setEditing(null)
    setValues(emptyValues(fields))
    setFieldErrors({})
    setFormError('')
    setDialogOpen(true)
  }

  function openEdit(row) {
    setEditing(row)
    setValues(valuesFromRow(fields, row))
    setFieldErrors({})
    setFormError('')
    setDialogOpen(true)
  }

  function closeDialog(open) {
    setDialogOpen(open)
    if (!open) {
      setFieldErrors({})
      setFormError('')
    }
  }

  function onChange(name, value) {
    setValues((v) => ({ ...v, [name]: value }))
    setFieldErrors((e) => {
      if (!e[name]) return e
      const next = { ...e }
      delete next[name]
      return next
    })
  }

  function submit(e) {
    e.preventDefault()
    setFormError('')
    setFieldErrors({})
    const payload = toPayload ? toPayload(values) : values
    const mutation = editing ? update : create
    const args = editing ? { id: editing.id, body: payload } : payload
    mutation.mutate(args, {
      onSuccess: () => {
        setDialogOpen(false)
        notify(editing ? strings.form.updated : strings.form.created)
      },
      onError: (err) => {
        setFieldErrors(err.fieldErrors || {})
        setFormError(errorDetail(err))
      },
    })
  }

  function confirmDelete() {
    if (!confirmRow) return
    setConfirmError('')
    remove.mutate(confirmRow.id, {
      onSuccess: () => {
        setConfirmRow(null)
        notify(strings.form.deleted)
      },
      onError: (err) => setConfirmError(errorDetail(err)),
    })
  }

  const busy = create.isPending || update.isPending
  const rows = Array.isArray(list.data) ? list.data : list.data?.content || []

  return (
    <div>
      <PageHeader
        title={title}
        summary={summary}
        action={
          <Button variant="primary" onClick={openCreate}>
            <Plus size={16} aria-hidden="true" />
            {addLabel}
          </Button>
        }
      />

      {list.isError ? (
        <InlineError detail={errorDetail(list.error)} onRetry={() => list.refetch()} />
      ) : null}

      {list.isPending ? <SkeletonLines lines={6} /> : null}

      {!list.isPending && !list.isError ? (
        <DataTable
          columns={columns}
          rows={rows}
          actions={(row) => (
            <>
              <Button
                variant="ghost"
                size="sm"
                onClick={() => openEdit(row)}
                aria-label={strings.actions.edit}
              >
                <Pencil size={15} aria-hidden="true" />
                {strings.actions.edit}
              </Button>
              <Button
                variant="ghost"
                size="sm"
                onClick={() => {
                  setConfirmError('')
                  setConfirmRow(row)
                }}
                aria-label={strings.actions.delete}
              >
                <Trash2 size={15} aria-hidden="true" />
                {strings.actions.delete}
              </Button>
            </>
          )}
          empty={
            <EmptyState
              title={emptyTitle}
              detail={emptyHint}
              action={
                <Button variant="primary" onClick={openCreate}>
                  {addLabel}
                </Button>
              }
            />
          }
        />
      ) : null}

      <FormDialog
        open={dialogOpen}
        onOpenChange={closeDialog}
        title={editing ? editLabel : addLabel}
        footer={
          <>
            <Button variant="secondary" onClick={() => closeDialog(false)} disabled={busy}>
              {strings.actions.cancel}
            </Button>
            <Button variant="primary" type="submit" form="crud-form" disabled={busy}>
              {strings.actions.save}
            </Button>
          </>
        }
      >
        <form id="crud-form" className="crud-form" onSubmit={submit}>
          {formError ? (
            <p className="form-error" role="alert">
              {formError}
            </p>
          ) : null}
          {fields.map((field) => (
            <div className="field" key={field.name}>
              <label className="field-label" htmlFor={`crud-${field.name}`}>
                {field.label}
                {field.required ? (
                  <span className="field-required" aria-hidden="true">
                    {' '}
                    *
                  </span>
                ) : null}
              </label>
              {field.type === 'select' ? (
                <select
                  id={`crud-${field.name}`}
                  className="select"
                  value={values[field.name]}
                  onChange={(e) => onChange(field.name, e.target.value)}
                  required={field.required}
                >
                  {(field.options || []).map((opt) => (
                    <option key={opt.value} value={opt.value}>
                      {opt.label}
                    </option>
                  ))}
                </select>
              ) : (
                <input
                  id={`crud-${field.name}`}
                  className="input"
                  type={field.type || 'text'}
                  value={values[field.name]}
                  onChange={(e) => onChange(field.name, e.target.value)}
                  required={field.required}
                  min={field.min}
                  step={field.step}
                  maxLength={field.maxLength}
                  inputMode={field.inputMode}
                />
              )}
              {field.hint ? <p className="field-hint">{field.hint}</p> : null}
              {fieldErrors[field.name] ? (
                <p className="field-error" role="alert">
                  {fieldErrors[field.name]}
                </p>
              ) : null}
            </div>
          ))}
        </form>
      </FormDialog>

      <ConfirmDialog
        open={Boolean(confirmRow)}
        onOpenChange={(v) => {
          if (!v) setConfirmRow(null)
        }}
        title={deleteTitle}
        body={deleteBody}
        confirmLabel={strings.actions.delete}
        busy={remove.isPending}
        error={confirmError}
        onConfirm={confirmDelete}
      />

      <ToastViewport toasts={toasts} onDismiss={dismiss} />
    </div>
  )
}
