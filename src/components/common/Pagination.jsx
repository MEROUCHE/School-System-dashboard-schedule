import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from './Button'
import { strings } from '../../lib/strings'
import './Pagination.css'

export function Pagination({ page, totalPages, totalElements, size, onPageChange }) {
  if (!totalPages || totalPages <= 1) return null
  const from = page * size + 1
  const to = Math.min((page + 1) * size, totalElements)

  return (
    <div className="pagination">
      <p className="pagination-summary">{strings.pagination.showing(from, to, totalElements)}</p>
      <div className="pagination-controls">
        <Button
          variant="secondary"
          size="sm"
          disabled={page <= 0}
          onClick={() => onPageChange(page - 1)}
          aria-label={strings.pagination.previousPage}
        >
          <ChevronLeft size={16} aria-hidden="true" />
          {strings.pagination.previous}
        </Button>
        <span className="pagination-page">{strings.pagination.page(page + 1, totalPages)}</span>
        <Button
          variant="secondary"
          size="sm"
          disabled={page >= totalPages - 1}
          onClick={() => onPageChange(page + 1)}
          aria-label={strings.pagination.nextPage}
        >
          {strings.pagination.next}
          <ChevronRight size={16} aria-hidden="true" />
        </Button>
      </div>
    </div>
  )
}
