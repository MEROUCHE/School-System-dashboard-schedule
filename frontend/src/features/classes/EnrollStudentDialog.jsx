import { useState } from 'react'
import { FormDialog } from '../../components/common/FormDialog'
import { SearchInput } from '../../components/common/SearchInput'
import { Pagination } from '../../components/common/Pagination'
import { StatusBadge } from '../../components/common/StatusBadge'
import { Button } from '../../components/common/Button'
import { SkeletonLines } from '../../components/common/Skeleton'
import { EmptyState } from '../../components/common/EmptyState'
import { useDebouncedValue } from '../../lib/hooks'
import { errorDetail } from '../../lib/errors'
import { fullName } from '../../lib/format'
import { strings } from '../../lib/strings'
import { useStudentSearch } from './hooks'

export function EnrollStudentDialog({
  open,
  onOpenChange,
  schoolClass,
  studentCount,
  mutation,
  onSuccess,
}) {
  const [search, setSearch] = useState('')
  const [error, setError] = useState('')
  const [page, setPage] = useState(0)
  const debouncedSearch = useDebouncedValue(search)
  const capacity = schoolClass?.capacity ?? null
  const isFull = capacity != null && studentCount >= capacity
  const { data, isPending, isError, refetch } = useStudentSearch({
    search: debouncedSearch,
    page,
    size: 8,
    sort: 'lastName,asc',
  })

  const academicYearId = schoolClass?.academicYear?.id
  const students = data?.content || []

  function choose(student) {
    setError('')
    mutation
      .mutateAsync(student.id)
      .then(() => {
        onOpenChange(false)
        setSearch('')
        setPage(0)
        onSuccess?.()
      })
      .catch((err) => setError(errorDetail(err)))
  }

  return (
    <FormDialog
      open={open}
      onOpenChange={onOpenChange}
      title={strings.classes.detail.enrollTitle}
      description={strings.classes.detail.enrollHint}
      size="lg"
    >
      {isFull ? (
        <div className="enroll-warning" role="note">
          <StatusBadge tone="warning">{strings.classes.detail.classFull}</StatusBadge>
          <p className="enroll-warning-detail">{strings.classes.detail.classFullHint}</p>
        </div>
      ) : null}

      <SearchInput
        value={search}
        onChange={(value) => {
          setSearch(value)
          setPage(0)
        }}
        onClear={() => setSearch('')}
        placeholder={strings.classes.detail.searchStudents}
        label={strings.classes.detail.searchStudents}
      />

      {isError ? (
        <div className="enroll-error" role="alert">
          <p>{strings.state.errorTitle}</p>
          <Button variant="secondary" size="sm" onClick={() => refetch()}>
            {strings.actions.retry}
          </Button>
        </div>
      ) : null}

      <div className="enroll-list" aria-live="polite">
        {isPending ? <SkeletonLines lines={5} /> : null}
        {!isPending && students.length === 0 ? (
          <EmptyState
            title={strings.classes.detail.noStudentsFound}
            detail={strings.classes.detail.noStudentsFoundHint}
          />
        ) : null}
        {students.map((student) => {
          const active = student.activeClass || null
          const activeHere = active?.id === schoolClass?.id
          const activeSameYear = Boolean(active && active.academicYearId === academicYearId)
          const disabled = isFull || activeHere || activeSameYear
          const reason = activeHere
            ? strings.classes.detail.alreadyInThisClass
            : activeSameYear
              ? strings.classes.detail.alreadyEnrolled
              : null

          return (
            <div className="enroll-row" key={student.id}>
              <div className="enroll-student">
                <p className="enroll-name">{fullName(student)}</p>
                <p className="enroll-meta">
                  {active
                    ? `${active.name}${activeSameYear ? ` · ${reason}` : ''}`
                    : strings.classes.detail.noActiveClass}
                </p>
              </div>
              {reason ? <StatusBadge tone="warning">{reason}</StatusBadge> : null}
              <Button
                variant="secondary"
                size="sm"
                onClick={() => choose(student)}
                disabled={disabled}
                title={reason || (isFull ? strings.classes.detail.classFull : undefined)}
              >
                {strings.classes.detail.enrollAction}
              </Button>
            </div>
          )
        })}
      </div>

      <Pagination
        page={data?.page || 0}
        totalPages={data?.totalPages || 0}
        totalElements={data?.totalElements || 0}
        size={data?.size || 8}
        onPageChange={setPage}
      />
      {error ? (
        <p className="enroll-error-inline" role="alert">
          {error}
        </p>
      ) : null}
    </FormDialog>
  )
}
