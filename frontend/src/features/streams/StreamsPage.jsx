import { createResourceApi } from '../setup/api'
import { CrudManager } from '../setup/CrudManager'
import { strings } from '../../lib/strings'

const api = createResourceApi('/streams')

export function StreamsPage() {
  return (
    <CrudManager
      resource={api}
      queryKey={['streams']}
      title={strings.streams.title}
      summary={strings.streams.summary}
      addLabel={strings.streams.add}
      editLabel={strings.streams.edit}
      emptyTitle={strings.streams.empty}
      emptyHint={strings.streams.emptyHint}
      columns={[
        { key: 'code', label: strings.streams.columns.code },
        { key: 'name', label: strings.streams.columns.name },
      ]}
      fields={[
        { name: 'code', label: strings.streams.fields.code, required: true, maxLength: 30 },
        { name: 'name', label: strings.streams.fields.name, required: true, maxLength: 120 },
      ]}
      toPayload={(v) => ({ code: v.code.trim(), name: v.name.trim() })}
      extraInvalidate={[['classes'], ['curriculum']]}
    />
  )
}
