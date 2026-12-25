import { useState } from 'react'
import { FormDialog } from '../../components/common/FormDialog'
import { Button } from '../../components/common/Button'
import { EmptyState } from '../../components/common/EmptyState'
import { SkeletonLines } from '../../components/common/Skeleton'
import { StatusBadge } from '../../components/common/StatusBadge'
import { useTeachersBySubject } from './hooks'
import { WEEKLY_HOURS_LIMIT } from '../../lib/constants'
import { errorDetail } from '../../lib/errors'
import { fullName } from '../../lib/format'
import { strings } from '../../lib/strings'
import './AssignTeacherDialog.css'

export function AssignTeacherDialog({ open, onOpenChange, row, mutation, onSuccess }) {
  const [selected, setSelected] = useState(null)
  const [error, setError] = useState('')
  const { data, isPending, isError, refetch } = useTeachersBySubject(
    row?.subject?.id,
    {
      page: 0,
      size: 100,
      sort: 'lastName,asc',
    },
    open,
  )

  if (!row) return null
  const teachers = data?.content || []

  function choose(teacher) {
    setSelected(teacher.id)
    setError('')
    mutation
      .mutateAsync({
        subjectId: row.subject.id,
        teacherId: teacher.id,
        assignmentId: row.assignmentId,
      })
      .then(() => {
        onOpenChange(false)
        setSelected(null)
        onSuccess?.()
      })
      .catch((err) => setError(errorDetail(err)))
  }

  return (
    <FormDialog
      open={open}
      onOpenChange={(v) => {
        onOpenChange(v)
        if (!v) {
          setSelected(null)
          setError('')
        }
      }}
      title={
        row.assignmentId
          ? strings.classes.detail.changeTeacher
          : strings.classes.detail.assignTeacher
      }
      description={`${row.subject.name} · ${strings.classes.detail.coefficient} ${row.coefficient} · ${row.weeklyHours}h`}
      size="lg"
    >
      {error ? (
        <p className="assign-error" role="alert">
          {error}
        </p>
      ) : null}
      {isError ? (
        <div className="assign-error" role="alert">
          <p>{strings.state.errorTitle}</p>
          <Button variant="secondary" size="sm" onClick={() => refetch()}>
            {strings.actions.retry}
          </Button>
        </div>
      ) : null}
      {isPending ? <SkeletonLines lines={5} /> : null}
      {!isPending && teachers.length === 0 ? (
        <EmptyState
          title={strings.classes.detail.noTeachers}
          detail={strings.classes.detail.noTeachersHint}
        />
      ) : null}
      <div className="teacher-list">
        {teachers.map((teacher) => {
          const weeklyHours = teacher.weeklyHours || 0
          const assignedHours = Number(row.weeklyHours) || 0
          const alreadyAssignedToRow = row.assignedTeacher?.id === teacher.id
          const projectedHours = weeklyHours + (alreadyAssignedToRow ? 0 : assignedHours)
          const wouldExceed = projectedHours > WEEKLY_HOURS_LIMIT
          return (
            <div className="teacher-row" key={teacher.id}>
              <div className="teacher-info">
                <p className="teacher-name">{fullName(teacher)}</p>
                <p className="teacher-meta">
                  {strings.classes.detail.classesTaught}: {teacher.classesCount || 0} ·{' '}
                  {strings.classes.detail.hoursTaught(weeklyHours, WEEKLY_HOURS_LIMIT)}
                </p>
              </div>
              {wouldExceed ? (
                <StatusBadge tone="warning">
                  {strings.classes.detail.wouldExceedWeeklyLimit(
                    projectedHours,
                    WEEKLY_HOURS_LIMIT,
                  )}
                </StatusBadge>
              ) : null}
              <Button
                variant={selected === teacher.id ? 'primary' : 'secondary'}
                size="sm"
                disabled={mutation.isPending}
                onClick={() => choose(teacher)}
              >
                {row.assignmentId
                  ? strings.classes.detail.changeTeacher
                  : strings.classes.detail.assignTeacher}
              </Button>
            </div>
          )
        })}
      </div>
    </FormDialog>
  )
}
