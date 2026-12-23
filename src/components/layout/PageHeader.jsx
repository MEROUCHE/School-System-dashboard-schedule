import './PageHeader.css'

export function PageHeader({ title, summary, action, children }) {
  return (
    <header className="page-header">
      <div className="page-header-top">
        <div className="page-header-text">
          <h1 className="page-title">{title}</h1>
          {summary ? <p className="page-summary">{summary}</p> : null}
        </div>
        {action ? <div className="page-header-action">{action}</div> : null}
      </div>
      {children ? <div className="page-header-extra">{children}</div> : null}
    </header>
  )
}
