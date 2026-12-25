export function locationPath(location) {
  return `${location.pathname}${location.search}${location.hash}`
}

export function safeReturnTo(value, fallback = '/') {
  if (typeof value !== 'string' || !value.startsWith('/') || value.startsWith('//')) {
    return fallback
  }
  if (value.includes('\\')) return fallback
  if (value === '/login' || value.startsWith('/login?') || value.startsWith('/login#')) {
    return fallback
  }
  if (
    value === '/change-password' ||
    value.startsWith('/change-password?') ||
    value.startsWith('/change-password#')
  ) {
    return fallback
  }
  return value
}
