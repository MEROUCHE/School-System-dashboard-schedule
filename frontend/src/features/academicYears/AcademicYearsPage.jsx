import { createResourceApi } from '../setup/api'
import { CrudManager } from '../setup/CrudManager'
import { formatDate } from '../../lib/format'
import { strings } from '../../lib/strings'

const api = createResourceApi('/academic-years')

export function AcademicYearsPage() {
  return (
    <CrudManager
      resource={api}
      queryKey={['academicYears']}
      title={strings.academicYears.title}
      summary={strings.academicYears.summary}
      addLabel={strings.academicYears.add}
      editLabel={strings.academicYears.edit}
      emptyTitle={strings.academicYears.empty}
      emptyHint={strings.academicYears.emptyHint}
      columns={[
        { key: 'label', label: strings.academicYears.columns.label },
        {
          key: 'startDate',
          label: strings.academicYears.columns.start,
          render: (row) => formatDate(row.startDate),
        },
        {
          key: 'endDate',
          label: strings.academicYears.columns.end,
          render: (row) => formatDate(row.endDate),
        },
      ]}
      fields={[
        { name: 'label', label: strings.academicYears.fields.label, required: true, maxLength: 20 },
        {
          name: 'startDate',
          label: strings.academicYears.fields.startDate,
          required: true,
          type: 'date',
        },
        {
          name: 'endDate',
          label: strings.academicYears.fields.endDate,
          required: true,
          type: 'date',
        },
      ]}
      toPayload={(v) => ({
        label: v.label.trim(),
        startDate: v.startDate,
        endDate: v.endDate,
      })}
      extraInvalidate={[['classes'], ['staffingOverview']]}
    />
  )
}
