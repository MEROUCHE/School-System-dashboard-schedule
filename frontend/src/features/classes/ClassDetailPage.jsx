import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ArrowLeft, UserPlus } from 'lucide-react'
import { PageHeader } from '../../components/layout/PageHeader'
import { Button } from '../../components/common/Button'
import { Chip } from '../../components/common/Chip'
import { StatusBadge } from '../../components/common/StatusBadge'
import { ProgressBar } from '../../components/common/ProgressBar'
import { Tabs } from '../../components/common/Tabs'
import { DataTable } from '../../components/common/DataTable'
import { EmptyState } from '../../components/common/EmptyState'
import { InlineError } from '../../components/common/InlineError'
import { SkeletonLines } from '../../components/common/Skeleton'
import { FormDialog } from '../../components/common/FormDialog'
import { Field } from '../../components/common/Field'
import { ConfirmDialog } from '../../components/common/ConfirmDialog'
import { ToastViewport } from '../../components/common/Toast'
import { formatDate, fullName } from '../../lib/format'
import { errorDetail } from '../../lib/errors'
import { strings } from '../../lib/strings'
import { ENROLLMENT_STATUSES } from '../../lib/constants'
import {
  useAssignTeacher,
  useClass,
  useClassStaffing,
  useClassStudents,
  useDeleteAssignment,
  useDeleteEnrollment,
  useEnrollStudent,
  useUpdateAssignment,
  useUpdateEnrollment,
} from './hooks'
import { EnrollStudentDialog } from './EnrollStudentDialog'
import { AssignTeacherDialog } from './AssignTeacherDialog'
import './ClassDetailPage.css'

export function ClassDetailPage() {
  const { id } = useParams()
  const classId = Number(id)
  const validClassId = Number.isInteger(classId) && classId > 0
  const [tab, setTab] = useState('overview')
  const [toasts, setToasts] = useState([])
  const [enrollOpen, setEnrollOpen] = useState(false)
  const [statusRow, setStatusRow] = useState(null)
  const [removeEnrollmentRow, setRemoveEnrollmentRow] = useState(null)
  const [assignmentRow, setAssignmentRow] = useState(null)
  const [removeAssignmentRow, setRemoveAssignmentRow] = useState(null)
  const [dialogError, setDialogError] = useState('')
  const [statusValue, setStatusValue] = useState('ACTIVE')

  const classQuery = useClass(classId)
  const studentsQuery = useClassStudents(classId)
  const staffingQuery = useClassStaffing(classId)

  const enrollMutation = useEnrollStudent(classId)
  const updateEnrollment = useUpdateEnrollment(classId)
  const deleteEnrollment = useDeleteEnrollment(classId)
  const assignMutation = useAssignTeacher(classId)
  const updateAssignment = useUpdateAssignment(classId)
  const deleteAssignment = useDeleteAssignment(classId)

  const schoolClass = classQuery.data
  const students = studentsQuery.data || []
  const staffing = staffingQuery.data || []
  const staffed = staffing.filter((row) => row.assignedTeacher).length
  const capacity = schoolClass?.capacity ?? null
  const isFull = capacity != null && students.length >= capacity

  const notify = (message, tone = 'success') =>
    setToasts((t) => [...t, { id: Date.now() + Math.random(), tone, message }])
  const dismiss = (toastId) => setToasts((t) => t.filter((x) => x.id !== toastId))

  const headerAction = (
    <div className="class-detail-actions">
      <Link to="/classes" className="btn btn-secondary">
        <ArrowLeft size={16} aria-hidden="true" />
        {strings.classes.allClasses}
      </Link>
      <Button
        variant="primary"
        onClick={() => setEnrollOpen(true)}
        disabled={isFull}
        title={isFull ? strings.classes.detail.classFull : undefined}
      >
        <UserPlus size={16} aria-hidden="true" />
        {strings.classes.detail.enrollStudent}
      </Button>
    </div>
  )

  if (!validClassId) {
    return (
      <div>
        <PageHeader title={strings.classes.fallbackTitle} summary="" />
        <InlineError detail={strings.state.notFoundDetail} />
      </div>
    )
  }

  if (classQuery.isPending) {
    return (
      <div>
        <PageHeader
          title={strings.classes.fallbackTitle}
          summary={strings.state.loading}
          action={headerAction}
        />
        <SkeletonLines lines={6} />
      </div>
    )
  }

  if (classQuery.isError) {
    return (
      <div>
        <PageHeader title={strings.classes.fallbackTitle} summary="" action={headerAction} />
        <InlineError detail={errorDetail(classQuery.error)} onRetry={() => classQuery.refetch()} />
      </div>
    )
  }

  const studentColumns = [
    {
      key: 'name',
      label: strings.students.columns.name,
      render: (row) => fullName(row),
    },
    {
      key: 'birthDate',
      label: strings.students.columns.birthDate,
      render: (row) => formatDate(row.birthDate),
    },
    {
      key: 'status',
      label: strings.classes.detail.status,
      render: () => <StatusBadge tone="success">{strings.enrollmentStatus.ACTIVE}</StatusBadge>,
    },
  ]

  const studentActions = (row) => (
    <>
      <Button
        variant="ghost"
        size="sm"
        onClick={() => {
          setStatusRow(row)
          setStatusValue('ACTIVE')
          setDialogError('')
        }}
      >
        {strings.classes.detail.statusChange}
      </Button>
      <Button
        variant="ghost"
        size="sm"
        onClick={() => {
          setRemoveEnrollmentRow(row)
          setDialogError('')
        }}
      >
        {strings.actions.remove}
      </Button>
    </>
  )

  const staffingColumns = [
    { key: 'subject', label: strings.classes.detail.subject, render: (row) => row.subject.name },
    {
      key: 'coefficient',
      label: strings.classes.detail.coefficient,
      render: (row) => row.coefficient,
    },
    {
      key: 'weeklyHours',
      label: strings.classes.detail.weeklyHours,
      render: (row) => `${row.weeklyHours}h`,
    },
    {
      key: 'teacher',
      label: strings.classes.detail.teacher,
      render: (row) =>
        row.assignedTeacher ? (
          fullName(row.assignedTeacher)
        ) : (
          <StatusBadge tone="warning">{strings.classes.detail.noTeacher}</StatusBadge>
        ),
    },
  ]

  const staffingActions = (row) => (
    <>
      <Button
        variant="ghost"
        size="sm"
        onClick={() => {
          setAssignmentRow(row)
          setDialogError('')
        }}
      >
        {row.assignmentId
          ? strings.classes.detail.changeTeacher
          : strings.classes.detail.assignTeacher}
      </Button>
      {row.assignmentId ? (
        <Button
          variant="ghost"
          size="sm"
          onClick={() => {
            setRemoveAssignmentRow(row)
            setDialogError('')
          }}
        >
          {strings.classes.detail.removeTeacher}
        </Button>
      ) : null}
    </>
  )

  const tabs = [
    {
      value: 'overview',
      label: strings.classes.detail.overview,
      content: <ClassOverview students={students} staffing={staffing} capacity={capacity} />,
    },
    {
      value: 'students',
      label: strings.classes.detail.students,
      content: (
        <div className="detail-panel">
          <p className="caption detail-caption">
            {strings.classes.detail.studentsSummary(students.length)}
          </p>
          {studentsQuery.isPending ? <SkeletonLines lines={5} /> : null}
          {studentsQuery.isError ? (
            <InlineError
              detail={errorDetail(studentsQuery.error)}
              onRetry={() => studentsQuery.refetch()}
            />
          ) : null}
          {!studentsQuery.isPending && !studentsQuery.isError ? (
            <DataTable
              columns={studentColumns}
              rows={students}
              rowKey={(row) => row.enrollmentId}
              actions={studentActions}
              empty={
                <EmptyState
                  title={strings.classes.detail.noStudents}
                  detail={strings.classes.detail.noStudentsHint}
                  action={
                    <Button variant="primary" onClick={() => setEnrollOpen(true)} disabled={isFull}>
                      {strings.classes.detail.enrollStudent}
                    </Button>
                  }
                />
              }
            />
          ) : null}
        </div>
      ),
    },
    {
      value: 'staffing',
      label: strings.classes.detail.staff,
      content: (
        <div className="detail-panel">
          <div className="staffing-summary">
            <div>
              <p className="caption detail-caption">{strings.classes.detail.staffing}</p>
              <p className="staffing-summary-title">
                {strings.classes.detail.staffSummary(staffed, staffing.length)}
              </p>
              <p className="staffing-summary-note">{strings.classes.detail.staffSummaryCaption}</p>
            </div>
            <div className="staffing-summary-bar">
              <ProgressBar value={staffed} max={staffing.length} label="" showValue={false} />
            </div>
          </div>
          {staffingQuery.isPending ? <SkeletonLines lines={5} /> : null}
          {staffingQuery.isError ? (
            <InlineError
              detail={errorDetail(staffingQuery.error)}
              onRetry={() => staffingQuery.refetch()}
            />
          ) : null}
          {!staffingQuery.isPending && !staffingQuery.isError ? (
            <DataTable
              columns={staffingColumns}
              rows={staffing}
              rowKey={(row) => row.subject.id}
              actions={staffingActions}
              empty={
                <EmptyState
                  title={strings.classes.detail.staff}
                  detail={strings.classes.detail.noTeachers}
                />
              }
            />
          ) : null}
        </div>
      ),
    },
  ]

  return (
    <div>
      <PageHeader
        title={schoolClass.name}
        summary={strings.classes.detail.overviewSummary}
        action={headerAction}
      />
      <div className="class-chips">
        <Chip label={strings.classes.detail.year}>{schoolClass.academicYear.label}</Chip>
        <Chip label={strings.classes.fields.level}>{schoolClass.level.name}</Chip>
        <Chip label={strings.classes.fields.stream}>{schoolClass.stream.name}</Chip>
        <Chip label={strings.classes.detail.room}>
          {schoolClass.homeRoom?.name || strings.classes.detail.noRoom}
        </Chip>
      </div>
      <div className="class-capacity">
        {capacity == null ? (
          <p>{strings.classes.detail.capacityOf(students.length, capacity)}</p>
        ) : (
          <ProgressBar
            value={students.length}
            max={capacity}
            label={strings.classes.detail.capacityOf(students.length, capacity)}
            showValue={false}
          />
        )}
      </div>
      <Tabs tabs={tabs} value={tab} onValueChange={setTab} />

      <EnrollStudentDialog
        open={enrollOpen}
        onOpenChange={setEnrollOpen}
        schoolClass={schoolClass}
        studentCount={students.length}
        mutation={enrollMutation}
        onSuccess={() => notify(strings.classes.detail.toast.enrolled)}
      />

      <FormDialog
        open={Boolean(statusRow)}
        onOpenChange={(v) => !v && setStatusRow(null)}
        title={strings.classes.detail.statusChangeTitle}
        footer={
          <>
            <Button variant="secondary" onClick={() => setStatusRow(null)}>
              {strings.actions.cancel}
            </Button>
            <Button
              variant="primary"
              disabled={updateEnrollment.isPending}
              onClick={() => {
                setDialogError('')
                updateEnrollment
                  .mutateAsync({
                    enrollmentId: statusRow.enrollmentId,
                    studentId: statusRow.id,
                    status: statusValue,
                  })
                  .then(() => {
                    setStatusRow(null)
                    notify(strings.classes.detail.toast.statusUpdated)
                  })
                  .catch((err) => setDialogError(errorDetail(err)))
              }}
            >
              {strings.actions.save}
            </Button>
          </>
        }
      >
        {dialogError ? (
          <p className="detail-dialog-error" role="alert">
            {dialogError}
          </p>
        ) : null}
        {statusRow ? (
          <Field label={fullName(statusRow)} htmlFor="enrollment-status">
            <select
              id="enrollment-status"
              className="select"
              value={statusValue}
              onChange={(e) => setStatusValue(e.target.value)}
            >
              {ENROLLMENT_STATUSES.map((status) => (
                <option key={status} value={status}>
                  {strings.enrollmentStatus[status]}
                </option>
              ))}
            </select>
          </Field>
        ) : null}
      </FormDialog>

      <ConfirmDialog
        open={Boolean(removeEnrollmentRow)}
        onOpenChange={(v) => !v && setRemoveEnrollmentRow(null)}
        title={strings.classes.detail.removeStudentTitle}
        body={strings.classes.detail.removeStudentBody}
        confirmLabel={strings.classes.detail.removeStudent}
        busy={deleteEnrollment.isPending}
        error={dialogError}
        onConfirm={() => {
          setDialogError('')
          deleteEnrollment
            .mutateAsync(removeEnrollmentRow.enrollmentId)
            .then(() => {
              setRemoveEnrollmentRow(null)
              notify(strings.classes.detail.toast.studentRemoved)
            })
            .catch((err) => setDialogError(errorDetail(err)))
        }}
      />

      <AssignTeacherDialog
        open={Boolean(assignmentRow)}
        onOpenChange={(v) => !v && setAssignmentRow(null)}
        row={assignmentRow}
        mutation={assignmentRow?.assignmentId ? updateAssignment : assignMutation}
        onSuccess={() => notify(strings.classes.detail.toast.assignmentSaved)}
      />

      <ConfirmDialog
        open={Boolean(removeAssignmentRow)}
        onOpenChange={(v) => !v && setRemoveAssignmentRow(null)}
        title={strings.classes.detail.removeTeacherTitle}
        body={strings.classes.detail.removeTeacherBody}
        confirmLabel={strings.classes.detail.removeTeacher}
        busy={deleteAssignment.isPending}
        error={dialogError}
        onConfirm={() => {
          setDialogError('')
          deleteAssignment
            .mutateAsync(removeAssignmentRow.assignmentId)
            .then(() => {
              setRemoveAssignmentRow(null)
              notify(strings.classes.detail.toast.teacherRemoved)
            })
            .catch((err) => setDialogError(errorDetail(err)))
        }}
      />

      <ToastViewport toasts={toasts} onDismiss={dismiss} />
    </div>
  )
}

function ClassOverview({ students, staffing, capacity }) {
  const staffed = staffing.filter((row) => row.assignedTeacher).length
  return (
    <div className="class-overview">
      <section className="class-overview-card">
        <p className="caption detail-caption">{strings.classes.detail.classFacts}</p>
        <dl className="fact-list">
          <div>
            <dt>{strings.classes.detail.studentsInClass}</dt>
            <dd>{students.length}</dd>
          </div>
          <div>
            <dt>{strings.classes.detail.capacity}</dt>
            <dd>{capacity == null ? strings.classes.detail.unlimited : capacity}</dd>
          </div>
          <div>
            <dt>{strings.classes.detail.staffing}</dt>
            <dd>{strings.classes.detail.staffSummary(staffed, staffing.length)}</dd>
          </div>
        </dl>
      </section>
      <section className="class-overview-card">
        <p className="caption detail-caption">{strings.classes.detail.capacity}</p>
        {capacity == null ? (
          <p>{strings.classes.detail.capacityOf(students.length, capacity)}</p>
        ) : (
          <ProgressBar
            value={students.length}
            max={capacity}
            label={strings.classes.detail.capacityOf(students.length, capacity)}
          />
        )}
      </section>
      <section className="class-overview-card">
        <p className="caption detail-caption">{strings.classes.detail.staffing}</p>
        <ProgressBar
          value={staffed}
          max={staffing.length}
          label={strings.classes.detail.staffSummary(staffed, staffing.length)}
        />
      </section>
    </div>
  )
}
