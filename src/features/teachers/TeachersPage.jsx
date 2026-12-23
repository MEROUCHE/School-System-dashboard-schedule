import { PageHeader } from '../../components/layout/PageHeader'
import { strings } from '../../lib/strings'

export function TeachersPage() {
  return (
    <div>
      <PageHeader title={strings.teachers.title} summary={strings.teachers.summary} />
      <p className="caption">This page will be built in the next phases.</p>
    </div>
  )
}
