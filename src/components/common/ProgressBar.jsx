import './ProgressBar.css'

export function ProgressBar({ value, max, label, tone = 'accent', showValue = false }) {
  const safeMax = max > 0 ? max : 1
  const pct = Math.max(0, Math.min(100, (value / safeMax) * 100))
  const currentTone = pct >= 100 && tone === 'accent' ? 'warning' : tone

  return (
    <div className="progress-block">
      {label || showValue ? (
        <div className="progress-meta">
          {label ? <span className="progress-label">{label}</span> : <span />}
          {showValue ? (
            <span className="progress-value">
              {value} / {max}
            </span>
          ) : null}
        </div>
      ) : null}
      <div
        className={`progress-track progress-${currentTone}`}
        role="progressbar"
        aria-valuenow={value}
        aria-valuemin={0}
        aria-valuemax={max}
        aria-label={label}
      >
        <div className="progress-fill" style={{ width: `${pct}%` }} />
      </div>
    </div>
  )
}
