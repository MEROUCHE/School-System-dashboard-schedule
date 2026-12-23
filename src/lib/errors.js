export function errorDetail(error) {
  if (!error) return ''
  if (error.fieldErrors && Object.keys(error.fieldErrors).length > 0) {
    return Object.values(error.fieldErrors)[0]
  }
  return error.detail || error.title || 'Something went wrong. Please try again.'
}
