import { PageHeader } from '../../components/layout/PageHeader'
import { strings } from '../../lib/strings'

export function OverviewPage() {
  return (
    <div>
      <PageHeader title={strings.overview.title} summary={strings.overview.summaryEmpty} />
      <p className="caption">This page will be built in the next phases.</p>
    </div>
  )
}
