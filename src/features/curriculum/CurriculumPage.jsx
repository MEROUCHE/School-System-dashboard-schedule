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
import { FilterBar, FilterSelect } from '../../components/common/FilterBar'
import { Pagination } from '../../components/common/Pagination'
import { ProgressBar } from '../../components/common/ProgressBar'
import { ToastViewport } from '../../components/common/Toast'
import { errorDetail } from '../../lib/errors'
import { strings } from '../../lib/strings'
import { createResourceApi } from '../setup/api'
import { useCrudMutations } from '../setup/useCrud'
import { useQuery } from '@tanstack/react-query'
import { api } from '../../lib/apiClient'
import './CurriculumPage.css'

const apiRes = createResourceApi('/curriculum')
const key = ['curriculum']

function options(items, allLabel, labelFn) {
  return [
    { value: '', label: allLabel },
    ...items.map((i) => ({ value: String(i.id), label: labelFn(i) })),
  ]
}

export function CurriculumPage() {
  const [levelId, setLevelId] = useState('')
  const [streamId, setStreamId] = useState('')
  const [page, setPage] = useState(0)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [editing, setEditing] = useState(null)
  const [values, setValues] = useState({
    levelId: '',
    streamId: '',
    subjectId: '',
    coefficient: '',
    weeklyHours: '',
  })
  const [fieldErrors, setFieldErrors] = useState({})
  const [formError, setFormError] = useState('')
  const [confirmRow, setConfirmRow] = useState(null)
  const [confirmError, setConfirmError] = useState('')
  const [toasts, setToasts] = useState([])

  const levels = useQuery({ queryKey: ['levels'], queryFn: () => api.get('/levels') })
  const streams = useQuery({ queryKey: ['streams'], queryFn: () => api.get('/streams') })
  const subjects = useQuery({ queryKey: ['subjects'], queryFn: () => api.get('/subjects') })

  const params = {
    ...(levelId ? { levelId: Number(levelId) } : {}),
    ...(streamId ? { streamId: Number(streamId) } : {}),
    page,
    size: 50,
  }
  const list = useQuery({ queryKey: [...key, params], queryFn: () => apiRes.list(params) })
  const { create, update, remove } = useCrudMutations({
    key,
    api: apiRes,
    extraInvalidate: [['classes']],
  })

  const notify = (message, tone = 'success') =>
    setToasts((t) => [...t, { id: Date.now() + Math.random(), tone, message }])
  const dismiss = (id) => setToasts((t) => t.filter((x) => x.id !== id))

  const rows = list.data?.content || []
  const totalWeekly = rows.reduce((sum, r) => sum + (Number(r.weeklyHours) || 0), 0)
  const hasPair = Boolean(levelId && streamId)

  function openCreate() {
    setEditing(null)
    setValues({
      levelId: levelId || '',
      streamId: streamId || '',
      subjectId: '',
      coefficient: '',
      weeklyHours: '',
    })
    setFieldErrors({})
    setFormError('')
    setDialogOpen(true)
  }
  function openEdit(row) {
    setEditing(row)
    setValues({
      levelId: String(row.level?.id ?? ''),
      streamId: String(row.stream?.id ?? ''),
      subjectId: String(row.subject?.id ?? ''),
      coefficient: String(row.coefficient ?? ''),
      weeklyHours: String(row.weeklyHours ?? ''),
    })
    setFieldErrors({})
    setFormError('')
    setDialogOpen(true)
  }
  function onChange(name, value) {
    setValues((v) => ({ ...v, [name]: value }))
    setFieldErrors((e) => {
      if (!e[name]) return e
      const n = { ...e }
      delete n[name]
      return n
    })
  }
  function submit(e) {
    e.preventDefault()
    setFormError('')
    setFieldErrors({})
    const payload = {
      levelId: Number(values.levelId),
      streamId: Number(values.streamId),
      subjectId: Number(values.subjectId),
      coefficient: Number(values.coefficient),
      weeklyHours: Number(values.weeklyHours),
    }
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
  const columns = [
    {
      key: 'subject',
      label: strings.curriculum.columns.subject,
      render: (r) => r.subject?.name || strings.common.emptyValue,
    },
    {
      key: 'coefficient',
      label: strings.curriculum.columns.coefficient,
      render: (r) => r.coefficient,
    },
    {
      key: 'weeklyHours',
      label: strings.curriculum.columns.weeklyHours,
      render: (r) => r.weeklyHours,
    },
  ]

  return (
    <div>
      <PageHeader
        title={strings.curriculum.title}
        summary={strings.curriculum.summary}
        action={
          <Button variant="primary" onClick={openCreate}>
            <Plus size={16} aria-hidden="true" />
            {strings.curriculum.add}
          </Button>
        }
      />

      <div className="curriculum-filters">
        <FilterBar>
          <FilterSelect
            label={strings.curriculum.fields.level}
            value={levelId}
            onChange={(v) => {
              setLevelId(v)
              setPage(0)
            }}
            options={options(levels.data || [], strings.curriculum.filters.level, (l) => l.name)}
          />
          <FilterSelect
            label={strings.curriculum.fields.stream}
            value={streamId}
            onChange={(v) => {
              setStreamId(v)
              setPage(0)
            }}
            options={options(streams.data || [], strings.curriculum.filters.stream, (s) => s.name)}
          />
        </FilterBar>
      </div>

      <div className="curriculum-slots">
        <div className="curriculum-slots-head">
          <p className="curriculum-slots-label">{strings.curriculum.weeklyHoursLabel}</p>
          <p className="curriculum-slots-value">
            {hasPair
              ? strings.curriculum.slotsValue(totalWeekly)
              : strings.curriculum.selectLevelStream}
          </p>
        </div>
        {hasPair ? (
          <ProgressBar
            value={totalWeekly}
            max={35}
            label={strings.curriculum.slotsCaption}
            showValue
          />
        ) : null}
      </div>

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
              <Button variant="ghost" size="sm" onClick={() => openEdit(row)}>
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
              >
                <Trash2 size={15} aria-hidden="true" />
                {strings.actions.delete}
              </Button>
            </>
          )}
          empty={
            <EmptyState
              title={strings.curriculum.empty}
              detail={strings.curriculum.emptyHint}
              action={
                <Button variant="primary" onClick={openCreate}>
                  {strings.curriculum.add}
                </Button>
              }
            />
          }
        />
      ) : null}

      <Pagination
        page={list.data?.page || 0}
        totalPages={list.data?.totalPages || 0}
        totalElements={list.data?.totalElements || 0}
        size={list.data?.size || 50}
        onPageChange={setPage}
      />

      <FormDialog
        open={dialogOpen}
        onOpenChange={(v) => {
          setDialogOpen(v)
          if (!v) {
            setFieldErrors({})
            setFormError('')
          }
        }}
        title={editing ? strings.curriculum.edit : strings.curriculum.add}
        footer={
          <>
            <Button variant="secondary" onClick={() => setDialogOpen(false)} disabled={busy}>
              {strings.actions.cancel}
            </Button>
            <Button variant="primary" type="submit" form="curriculum-form" disabled={busy}>
              {strings.actions.save}
            </Button>
          </>
        }
      >
        <form id="curriculum-form" className="crud-form" onSubmit={submit}>
          {formError ? (
            <p className="form-error" role="alert">
              {formError}
            </p>
          ) : null}
          <div className="field">
            <label className="field-label" htmlFor="cur-level">
              {strings.curriculum.fields.level}
              <span className="field-required"> *</span>
            </label>
            <select
              id="cur-level"
              className="select"
              value={values.levelId}
              onChange={(e) => onChange('levelId', e.target.value)}
              required
            >
              <option value="">{strings.curriculum.filters.level}</option>
              {(levels.data || []).map((l) => (
                <option key={l.id} value={l.id}>
                  {l.name}
                </option>
              ))}
            </select>
            {fieldErrors.levelId ? (
              <p className="field-error" role="alert">
                {fieldErrors.levelId}
              </p>
            ) : null}
          </div>
          <div className="field">
            <label className="field-label" htmlFor="cur-stream">
              {strings.curriculum.fields.stream}
              <span className="field-required"> *</span>
            </label>
            <select
              id="cur-stream"
              className="select"
              value={values.streamId}
              onChange={(e) => onChange('streamId', e.target.value)}
              required
            >
              <option value="">{strings.curriculum.filters.stream}</option>
              {(streams.data || []).map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
            </select>
            {fieldErrors.streamId ? (
              <p className="field-error" role="alert">
                {fieldErrors.streamId}
              </p>
            ) : null}
          </div>
          <div className="field">
            <label className="field-label" htmlFor="cur-subject">
              {strings.curriculum.fields.subject}
              <span className="field-required"> *</span>
            </label>
            <select
              id="cur-subject"
              className="select"
              value={values.subjectId}
              onChange={(e) => onChange('subjectId', e.target.value)}
              required
            >
              <option value="">{strings.subjects.add.replace('Add ', 'Select ')}</option>
              {(subjects.data || []).map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name} ({s.code})
                </option>
              ))}
            </select>
            {fieldErrors.subjectId ? (
              <p className="field-error" role="alert">
                {fieldErrors.subjectId}
              </p>
            ) : null}
          </div>
          <div className="field">
            <label className="field-label" htmlFor="cur-coeff">
              {strings.curriculum.fields.coefficient}
              <span className="field-required"> *</span>
            </label>
            <input
              id="cur-coeff"
              className="input"
              type="number"
              min="0.5"
              step="0.5"
              value={values.coefficient}
              onChange={(e) => onChange('coefficient', e.target.value)}
              required
            />
            {fieldErrors.coefficient ? (
              <p className="field-error" role="alert">
                {fieldErrors.coefficient}
              </p>
            ) : null}
          </div>
          <div className="field">
            <label className="field-label" htmlFor="cur-hours">
              {strings.curriculum.fields.weeklyHours}
              <span className="field-required"> *</span>
            </label>
            <input
              id="cur-hours"
              className="input"
              type="number"
              min="1"
              step="1"
              value={values.weeklyHours}
              onChange={(e) => onChange('weeklyHours', e.target.value)}
              required
            />
            {fieldErrors.weeklyHours ? (
              <p className="field-error" role="alert">
                {fieldErrors.weeklyHours}
              </p>
            ) : null}
          </div>
        </form>
      </FormDialog>

      <ConfirmDialog
        open={Boolean(confirmRow)}
        onOpenChange={(v) => {
          if (!v) setConfirmRow(null)
        }}
        title={strings.form.deleteConfirmTitle}
        body={strings.form.deleteConfirmBody}
        confirmLabel={strings.actions.delete}
        busy={remove.isPending}
        error={confirmError}
        onConfirm={confirmDelete}
      />
      <ToastViewport toasts={toasts} onDismiss={dismiss} />
    </div>
  )
}
