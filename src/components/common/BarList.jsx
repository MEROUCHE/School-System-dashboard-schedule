import { formatNumber } from '../../lib/format'
import { strings } from '../../lib/strings'
import './BarList.css'

export function BarList({ items, valueLabel, emptyMessage = strings.common.noData }) {
  if (!items || items.length === 0) {
    return <p className="bar-list-empty">{emptyMessage}</p>
  }
  const max = Math.max(...items.map((i) => Number(i.value) || 0), 1)

  return (
    <div className="bar-list">
      {valueLabel ? (
        <div className="bar-list-header" aria-hidden="true">
          <span />
          <span className="bar-list-value-label">{valueLabel}</span>
        </div>
      ) : null}
      <ul className="bar-list-items">
        {items.map((item) => {
          const pct = ((Number(item.value) || 0) / max) * 100
          return (
            <li className="bar-list-item" key={item.label}>
              <span className="bar-list-label" title={item.label}>
                {item.label}
              </span>
              <div className="bar-list-track" aria-hidden="true">
                <div className="bar-list-fill" style={{ width: `${pct}%` }} />
              </div>
              <span className="bar-list-value">{formatNumber(item.value)}</span>
            </li>
          )
        })}
      </ul>
    </div>
  )
}
