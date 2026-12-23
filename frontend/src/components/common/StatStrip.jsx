import { ArrowDownRight, ArrowUpRight, Minus } from 'lucide-react'
import { strings } from '../../lib/strings'
import './StatStrip.css'

export function StatStrip({ stats }) {
  return (
    <div className="stat-strip" role="list" aria-label={strings.common.keyFigures}>
      {stats.map((stat) => (
        <div className="stat-cell" role="listitem" key={stat.label}>
          <p className="caption stat-label">{stat.label}</p>
          <div className="stat-value-row">
            <span className="stat-value">{stat.value}</span>
            {stat.suffix ? <span className="stat-suffix">{stat.suffix}</span> : null}
          </div>
          {stat.delta ? (
            <Delta value={stat.delta} tone={stat.deltaTone} />
          ) : (
            <div className="stat-delta-placeholder" />
          )}
          {stat.caption ? <p className="stat-caption">{stat.caption}</p> : null}
        </div>
      ))}
    </div>
  )
}

function Delta({ value, tone = 'neutral' }) {
  const Icon = tone === 'positive' ? ArrowUpRight : tone === 'negative' ? ArrowDownRight : Minus
  return (
    <p className={`stat-delta stat-delta-${tone}`}>
      <Icon size={14} aria-hidden="true" />
      <span>{value}</span>
    </p>
  )
}
