import './StatusBadge.css'

const toneClass = {
  neutral: 'badge-neutral',
  accent: 'badge-accent',
  success: 'badge-success',
  warning: 'badge-warning',
  danger: 'badge-danger',
}

export function StatusBadge({ tone = 'neutral', children }) {
  return <span className={`badge ${toneClass[tone] || toneClass.neutral}`}>{children}</span>
}
