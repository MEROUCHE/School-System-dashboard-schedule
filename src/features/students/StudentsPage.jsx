import { PageHeader } from '../../components/layout/PageHeader'
import { strings } from '../../lib/strings'

export function StudentsPage() {
  return (
    <div>
      <PageHeader title={strings.students.title} summary={strings.students.summary} />
      <p className="caption">This page will be built in the next phases.</p>
    </div>
  )
}
