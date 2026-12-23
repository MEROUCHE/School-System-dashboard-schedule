import './EmptyState.css'

export function EmptyState({ title, detail, action, icon }) {
  return (
    <div className="empty-state">
      {icon ? (
        <div className="empty-state-icon" aria-hidden="true">
          {icon}
        </div>
      ) : null}
      <p className="empty-state-title">{title}</p>
      {detail ? <p className="empty-state-detail">{detail}</p> : null}
      {action ? <div className="empty-state-action">{action}</div> : null}
    </div>
  )
}
