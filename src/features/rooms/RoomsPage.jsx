import { createResourceApi } from '../setup/api'
import { CrudManager } from '../setup/CrudManager'
import { strings } from '../../lib/strings'

const api = createResourceApi('/rooms')

export function RoomsPage() {
  return (
    <CrudManager
      resource={api}
      queryKey={['rooms']}
      title={strings.rooms.title}
      summary={strings.rooms.summary}
      addLabel={strings.rooms.add}
      editLabel={strings.rooms.edit}
      emptyTitle={strings.rooms.empty}
      emptyHint={strings.rooms.emptyHint}
      columns={[
        { key: 'name', label: strings.rooms.columns.name },
        { key: 'capacity', label: strings.rooms.columns.capacity },
        { key: 'roomType', label: strings.rooms.columns.type },
      ]}
      fields={[
        { name: 'name', label: strings.rooms.fields.name, required: true, maxLength: 50 },
        {
          name: 'capacity',
          label: strings.rooms.fields.capacity,
          required: true,
          type: 'number',
          min: 1,
          inputMode: 'numeric',
        },
        {
          name: 'roomType',
          label: strings.rooms.fields.roomType,
          required: true,
          maxLength: 30,
        },
      ]}
      toPayload={(v) => ({
        name: v.name.trim(),
        capacity: Number(v.capacity),
        roomType: v.roomType.trim(),
      })}
      extraInvalidate={[['classes']]}
    />
  )
}
