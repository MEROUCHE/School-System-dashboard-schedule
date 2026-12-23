import { Link } from 'react-router-dom'
import { PageHeader } from '../../components/layout/PageHeader'
import { strings } from '../../lib/strings'

export function NotFoundPage() {
  return (
    <div>
      <PageHeader title={strings.state.notFound} summary={strings.state.notFoundDetail} />
      <Link className="btn btn-secondary" to="/">
        Go to overview
      </Link>
    </div>
  )
}
