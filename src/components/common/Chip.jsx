import './Chip.css'

export function Chip({ label, children }) {
  return (
    <span className="chip">
      {label ? <span className="chip-label">{label}</span> : null}
      <span className="chip-value">{children}</span>
    </span>
  )
}
