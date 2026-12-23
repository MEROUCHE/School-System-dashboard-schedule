const API_BASE = import.meta.env.VITE_API_BASE ?? '/api/v1'

/**
 * Small error object used across the app.
 * @typedef {{ status: number, title: string, detail: string, fieldErrors: Record<string,string>, raw: unknown }} ApiError
 */

function isObject(value) {
  return value !== null && typeof value === 'object'
}

function pickFieldErrors(problem) {
  const fieldErrors = {}
  if (!isObject(problem)) return fieldErrors

  // Common ProblemDetail shapes: { errors: {field: msg} } or { violations: [{field,message}] }
  if (isObject(problem.errors)) {
    for (const [key, value] of Object.entries(problem.errors)) {
      if (typeof value === 'string') fieldErrors[key] = value
      else if (Array.isArray(value) && typeof value[0] === 'string') fieldErrors[key] = value[0]
      else if (isObject(value) && typeof value.message === 'string')
        fieldErrors[key] = value.message
    }
  }

  // Spring ProblemDetail here uses: { errors: [{ field, message }] }
  if (Array.isArray(problem.errors)) {
    for (const v of problem.errors) {
      if (isObject(v) && typeof v.field === 'string') {
        fieldErrors[v.field] = v.message || v.detail || 'Invalid value'
      }
    }
  }

  if (Array.isArray(problem.violations)) {
    for (const v of problem.violations) {
      if (isObject(v) && typeof v.field === 'string') {
        fieldErrors[v.field] = v.message || v.detail || 'Invalid value'
      }
    }
  }

  // Spring validation sometimes uses "invalidParams" or "fieldErrors"
  if (Array.isArray(problem.invalidParams)) {
    for (const v of problem.invalidParams) {
      if (isObject(v) && typeof v.name === 'string') {
        fieldErrors[v.name] = v.reason || v.message || 'Invalid value'
      }
    }
  }
  if (Array.isArray(problem.fieldErrors)) {
    for (const v of problem.fieldErrors) {
      if (isObject(v) && typeof v.field === 'string') {
        fieldErrors[v.field] = v.defaultMessage || v.message || 'Invalid value'
      }
    }
  }

  return fieldErrors
}

async function parseBody(response) {
  const text = await response.text()
  if (!text) return null
  try {
    return JSON.parse(text)
  } catch {
    return text
  }
}

function buildUrl(path, params) {
  const base = API_BASE.endsWith('/') ? API_BASE.slice(0, -1) : API_BASE
  const cleanPath = path.startsWith('/') ? path : `/${path}`
  const url = new URL(`${base}${cleanPath}`, window.location.origin)

  if (params && typeof params === 'object') {
    for (const [key, value] of Object.entries(params)) {
      if (value === undefined || value === null || value === '') continue
      if (Array.isArray(value)) {
        for (const item of value) url.searchParams.append(key, String(item))
      } else {
        url.searchParams.set(key, String(value))
      }
    }
  }

  return url.toString()
}

/**
 * @returns {Promise<any>}
 */
export async function request(path, { method = 'GET', params, body, signal } = {}) {
  const url = buildUrl(path, params)
  const options = {
    method,
    signal,
    headers: {
      Accept: 'application/json',
    },
  }

  if (body !== undefined) {
    options.headers['Content-Type'] = 'application/json'
    options.body = JSON.stringify(body)
  }

  let response
  try {
    response = await fetch(url, options)
  } catch (err) {
    // Network error / server unreachable.
    const error = {
      status: 0,
      title: 'Network error',
      detail: 'Could not reach the server. Check that the backend is running.',
      fieldErrors: {},
      raw: err,
    }
    throw error
  }

  if (response.status === 204) return null

  const data = await parseBody(response)

  if (!response.ok) {
    const problem = isObject(data) ? data : {}
    const error = {
      status: response.status,
      title: problem.title || problem.error || `Request failed (${response.status})`,
      detail: problem.detail || problem.message || '',
      fieldErrors: pickFieldErrors(problem),
      raw: data,
    }
    throw error
  }

  return data
}

export const api = {
  get: (path, params, options) => request(path, { ...options, method: 'GET', params }),
  post: (path, body, options) => request(path, { ...options, method: 'POST', body }),
  put: (path, body, options) => request(path, { ...options, method: 'PUT', body }),
  del: (path, options) => request(path, { ...options, method: 'DELETE' }),
}
