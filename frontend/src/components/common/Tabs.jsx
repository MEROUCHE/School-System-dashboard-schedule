import * as TabsPrimitive from '@radix-ui/react-tabs'
import { strings } from '../../lib/strings'
import './Tabs.css'

export function Tabs({ tabs, value, onValueChange }) {
  return (
    <TabsPrimitive.Root value={value} onValueChange={onValueChange} className="tabs">
      <TabsPrimitive.List className="tabs-list" aria-label={strings.common.sections}>
        {tabs.map((tab) => (
          <TabsPrimitive.Trigger key={tab.value} value={tab.value} className="tab-trigger">
            {tab.label}
          </TabsPrimitive.Trigger>
        ))}
      </TabsPrimitive.List>
      {tabs.map((tab) => (
        <TabsPrimitive.Content key={tab.value} value={tab.value} className="tab-content">
          {tab.content}
        </TabsPrimitive.Content>
      ))}
    </TabsPrimitive.Root>
  )
}
