import { ArrowDown, ArrowUp, ArrowUpDown } from 'lucide-react'
import { Skeleton } from './Skeleton'
import { strings } from '../../lib/strings'
import './DataTable.css'

export function DataTable({
  columns,
  rows,
  rowKey = (row) => row.id,
  actions,
  sort,
  onSort,
  loading,
  empty,
  className = '',
}) {
  const headers = [...columns]
  if (actions)
    headers.push({
      key: '__actions',
      label: <span className="sr-only">{strings.common.actions}</span>,
    })

  return (
    <div className={`data-table-wrap ${className}`.trim()}>
      <table className="data-table">
        <thead>
          <tr>
            {headers.map((col) => {
              const sortable = Boolean(col.sortable && onSort)
              const active = sort?.field === col.sortField
              return (
                <th key={col.key} scope="col" className={col.headerClassName}>
                  {sortable ? (
                    <button
                      type="button"
                      className="th-sort"
                      onClick={() => onSort(col.sortField)}
                      aria-label={strings.common.sortBy(
                        typeof col.label === 'string' ? col.label : col.key,
                      )}
                    >
                      {col.label}
                      {active ? (
                        sort.direction === 'asc' ? (
                          <ArrowUp size={13} aria-hidden="true" />
                        ) : (
                          <ArrowDown size={13} aria-hidden="true" />
                        )
                      ) : (
                        <ArrowUpDown size={13} aria-hidden="true" />
                      )}
                    </button>
                  ) : (
                    col.label
                  )}
                </th>
              )
            })}
          </tr>
        </thead>
        <tbody>
          {loading
            ? Array.from({ length: 4 }).map((_, i) => (
                <tr key={`sk-${i}`} className="data-table-skeleton-row">
                  {headers.map((col) => (
                    <td key={col.key}>
                      <Skeleton height={14} width={i === 0 ? '70%' : '55%'} />
                    </td>
                  ))}
                </tr>
              ))
            : rows.map((row) => (
                <tr key={rowKey(row)}>
                  {columns.map((col) => (
                    <td key={col.key} data-label={col.label} className={col.cellClassName}>
                      {col.render ? col.render(row) : row[col.key]}
                    </td>
                  ))}
                  {actions ? <td className="data-table-actions">{actions(row)}</td> : null}
                </tr>
              ))}
        </tbody>
      </table>
      {!loading && rows.length === 0 ? <div className="data-table-empty">{empty}</div> : null}
    </div>
  )
}
