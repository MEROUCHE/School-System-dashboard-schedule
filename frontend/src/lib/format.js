export function formatDate(value) {
  if (!value) return '—'
  const date = new Date(`${value}T00:00:00`)
  if (Number.isNaN(date.getTime())) return String(value)
  return new Intl.DateTimeFormat('en-GB', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(date)
}

export function formatNumber(value) {
  if (value === null || value === undefined || value === '') return '—'
  return new Intl.NumberFormat('en-GB').format(value)
}

export function fullName(person) {
  if (!person) return '—'
  return [person.firstName, person.lastName].filter(Boolean).join(' ')
}

export function pluralise(count, singular, plural) {
  return count === 1 ? singular : plural
}
