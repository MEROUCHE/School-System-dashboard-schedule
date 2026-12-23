import { useId } from 'react'
import { Search, X } from 'lucide-react'
import { strings } from '../../lib/strings'
import './SearchInput.css'

export function SearchInput({ value, onChange, placeholder, label, onClear, disabled }) {
  const id = useId()

  return (
    <div className="search-input">
      <Search size={16} className="search-input-icon" aria-hidden="true" />
      <label className="sr-only" htmlFor={id}>
        {label || placeholder || strings.common.searchFallback}
      </label>
      <input
        id={id}
        className="input search-input-field"
        type="search"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        disabled={disabled}
      />
      {value ? (
        <button
          type="button"
          className="search-clear"
          onClick={onClear}
          aria-label={strings.common.clearSearch}
        >
          <X size={15} aria-hidden="true" />
        </button>
      ) : null}
    </div>
  )
}
