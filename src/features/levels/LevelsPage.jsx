import { createResourceApi } from '../setup/api'
import { CrudManager } from '../setup/CrudManager'
import { strings } from '../../lib/strings'

const api = createResourceApi('/levels')

export function LevelsPage() {
  return (
    <CrudManager
      resource={api}
      queryKey={['levels']}
      title={strings.levels.title}
      summary={strings.levels.summary}
      addLabel={strings.levels.add}
      editLabel={strings.levels.edit}
      emptyTitle={strings.levels.empty}
      emptyHint={strings.levels.emptyHint}
      columns={[
        { key: 'name', label: strings.levels.columns.name },
        { key: 'orderNo', label: strings.levels.columns.order },
      ]}
      fields={[
        { name: 'name', label: strings.levels.fields.name, required: true, maxLength: 20 },
        {
          name: 'orderNo',
          label: strings.levels.fields.orderNo,
          required: true,
          type: 'number',
          min: 0,
          inputMode: 'numeric',
        },
      ]}
      toPayload={(v) => ({ name: v.name.trim(), orderNo: Number(v.orderNo) })}
      extraInvalidate={[['classes'], ['curriculum']]}
    />
  )
}
