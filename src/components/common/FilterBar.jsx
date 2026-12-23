import { useId } from 'react'
import './FilterBar.css'

export function FilterBar({ children, className = '' }) {
  return <div className={`filter-bar ${className}`.trim()}>{children}</div>
}

export function FilterSelect({ label, value, onChange, options, disabled, note }) {
  const id = useId()

  return (
    <div className="filter-item">
      <label className="caption filter-label" htmlFor={id}>
        {label}
      </label>
      <select
        id={id}
        className="select filter-select"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        disabled={disabled}
      >
        {options.map((opt) => (
          <option key={opt.value} value={opt.value}>
            {opt.label}
          </option>
        ))}
      </select>
      {note ? <p className="filter-note">{note}</p> : null}
    </div>
  )
}
