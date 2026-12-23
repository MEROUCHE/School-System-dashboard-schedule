import { createResourceApi } from '../setup/api'
import { CrudManager } from '../setup/CrudManager'
import { strings } from '../../lib/strings'

const api = createResourceApi('/subjects')

export function SubjectsPage() {
  return (
    <CrudManager
      resource={api}
      queryKey={['subjects']}
      title={strings.subjects.title}
      summary={strings.subjects.summary}
      addLabel={strings.subjects.add}
      editLabel={strings.subjects.edit}
      emptyTitle={strings.subjects.empty}
      emptyHint={strings.subjects.emptyHint}
      columns={[
        { key: 'code', label: strings.subjects.columns.code },
        { key: 'name', label: strings.subjects.columns.name },
      ]}
      fields={[
        {
          name: 'code',
          label: strings.subjects.fields.code,
          required: true,
          maxLength: 50,
        },
        {
          name: 'name',
          label: strings.subjects.fields.name,
          required: true,
          maxLength: 120,
        },
      ]}
      toPayload={(v) => ({ code: v.code.trim(), name: v.name.trim() })}
      extraInvalidate={[['curriculum'], ['teachers']]}
    />
  )
}
