import { useState } from 'react'
import { Link } from 'react-router-dom'
import { PageHeader } from '../../components/layout/PageHeader'
import { DataTable } from '../../components/common/DataTable'
import { FilterBar, FilterSelect } from '../../components/common/FilterBar'
import { EmptyState } from '../../components/common/EmptyState'
import { InlineError } from '../../components/common/InlineError'
import { Pagination } from '../../components/common/Pagination'
import { SkeletonLines } from '../../components/common/Skeleton'
import { errorDetail } from '../../lib/errors'
import { strings } from '../../lib/strings'
import { useClasses, useClassLookups } from './hooks'
import './ClassesPage.css'

function options(items, allLabel) {
  return [
    { value: '', label: allLabel },
    ...items.map((item) => ({ value: String(item.id), label: item.label || item.name })),
  ]
}

export function ClassesPage() {
  const [year, setYear] = useState('')
  const [level, setLevel] = useState('')
  const [stream, setStream] = useState('')
  const [page, setPage] = useState(0)

  const lookups = useClassLookups()
  const query = useClasses({
    academicYearId: year ? Number(year) : undefined,
    levelId: level ? Number(level) : undefined,
    streamId: stream ? Number(stream) : undefined,
    page,
    size: 12,
    sort: 'name,asc',
  })

  const rows = query.data?.content || []
  const hasFilters = Boolean(year || level || stream)
  const filterNote = (result) =>
    result.isPending
      ? strings.classes.filters.loading
      : result.isError
        ? strings.classes.filters.error
        : undefined

  const columns = [
    {
      key: 'name',
      label: strings.classes.columns.name,
      render: (row) => (
        <Link className="class-list-link" to={`/classes/${row.id}`}>
          {row.name}
        </Link>
      ),
    },
    {
      key: 'level',
      label: strings.classes.columns.level,
      render: (row) => row.level?.name || strings.common.emptyValue,
    },
    {
      key: 'stream',
      label: strings.classes.columns.stream,
      render: (row) => row.stream?.name || strings.common.emptyValue,
    },
    {
      key: 'year',
      label: strings.classes.columns.year,
      render: (row) => row.academicYear?.label || strings.common.emptyValue,
    },
    {
      key: 'room',
      label: strings.classes.columns.room,
      render: (row) => row.homeRoom?.name || strings.classes.detail.noRoom,
    },
    {
      key: 'capacity',
      label: strings.classes.columns.capacity,
      render: (row) => row.capacity,
    },
  ]

  function updateFilter(setter, value) {
    setter(value)
    setPage(0)
  }

  return (
    <div>
      <PageHeader title={strings.classes.title} summary={strings.classes.summary} />

      <div className="class-filters">
        <FilterBar>
          <FilterSelect
            label={strings.classes.fields.academicYear}
            value={year}
            onChange={(value) => updateFilter(setYear, value)}
            options={options(lookups.years.data || [], strings.classes.filters.year)}
            disabled={lookups.years.isPending || lookups.years.isError}
            note={filterNote(lookups.years)}
          />
          <FilterSelect
            label={strings.classes.fields.level}
            value={level}
            onChange={(value) => updateFilter(setLevel, value)}
            options={options(lookups.levels.data || [], strings.classes.filters.level)}
            disabled={lookups.levels.isPending || lookups.levels.isError}
            note={filterNote(lookups.levels)}
          />
          <FilterSelect
            label={strings.classes.fields.stream}
            value={stream}
            onChange={(value) => updateFilter(setStream, value)}
            options={options(lookups.streams.data || [], strings.classes.filters.stream)}
            disabled={lookups.streams.isPending || lookups.streams.isError}
            note={filterNote(lookups.streams)}
          />
        </FilterBar>
      </div>

      {query.isError ? (
        <InlineError detail={errorDetail(query.error)} onRetry={() => query.refetch()} />
      ) : null}

      {query.isPending ? <SkeletonLines lines={6} /> : null}

      {!query.isPending && !query.isError ? (
        <DataTable
          columns={columns}
          rows={rows}
          empty={
            <EmptyState
              title={hasFilters ? strings.classes.noMatch : strings.classes.empty}
              detail={hasFilters ? undefined : strings.classes.emptyHint}
            />
          }
        />
      ) : null}

      <Pagination
        page={query.data?.page || 0}
        totalPages={query.data?.totalPages || 0}
        totalElements={query.data?.totalElements || 0}
        size={query.data?.size || 12}
        onPageChange={setPage}
      />
    </div>
  )
}
