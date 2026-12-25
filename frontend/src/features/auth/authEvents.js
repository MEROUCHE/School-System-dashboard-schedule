const listeners = new Set()

export function subscribeAuthEvents(listener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export function emitAuthEvent(event) {
  for (const listener of listeners) listener(event)
}
