import './ScoreRing.css'

export function ScoreRing({ value, max = 100, label, caption, size = 160, stroke = 10 }) {
  const safeMax = max > 0 ? max : 1
  const pct = Math.max(0, Math.min(1, value / safeMax))
  const radius = (size - stroke) / 2
  const circumference = 2 * Math.PI * radius
  const offset = circumference * (1 - pct)
  const center = size / 2

  return (
    <div className="score-ring">
      <div className="score-ring-graphic" style={{ width: size, height: size }}>
        <svg
          width={size}
          height={size}
          viewBox={`0 0 ${size} ${size}`}
          role="img"
          aria-label={label ? `${label}: ${value} of ${max}` : `${value} of ${max}`}
        >
          <circle
            cx={center}
            cy={center}
            r={radius}
            fill="none"
            stroke="#e9ecea"
            strokeWidth={stroke}
          />
          <circle
            cx={center}
            cy={center}
            r={radius}
            fill="none"
            stroke="var(--color-accent)"
            strokeWidth={stroke}
            strokeLinecap="round"
            strokeDasharray={circumference}
            strokeDashoffset={offset}
            transform={`rotate(-90 ${center} ${center})`}
            className="score-ring-progress"
          />
        </svg>
        <div className="score-ring-center">
          <span className="score-ring-value">{value}</span>
          <span className="score-ring-max">{max === 100 ? '%' : `/ ${max}`}</span>
        </div>
      </div>
      {label ? <p className="score-ring-label">{label}</p> : null}
      {caption ? <p className="score-ring-caption">{caption}</p> : null}
    </div>
  )
}
