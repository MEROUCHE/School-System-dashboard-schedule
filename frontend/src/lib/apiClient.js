import { emitAuthEvent } from '../features/auth/authEvents'

const API_BASE = import.meta.env.VITE_API_BASE ?? '/api/v1'
const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS', 'TRACE'])
const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_HEADER = 'X-XSRF-TOKEN'

/**
 * Small error object used across the app.
 * @typedef {{ status: number, code: string | null, title: string, detail: string, fieldErrors: Record<string,string>, raw: unknown }} ApiError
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

function readCookie(name) {
  const prefix = `${name}=`
  const entry = document.cookie.split('; ').find((part) => part.startsWith(prefix))
  if (!entry) return null
  const raw = entry.slice(prefix.length)
  try {
    return decodeURIComponent(raw)
  } catch {
    return raw
  }
}

async function ensureCsrfToken() {
  const existing = readCookie(CSRF_COOKIE)
  if (existing) return existing

  // A session probe always returns the CSRF cookie when it is missing (even on 401).
  try {
    await fetch(buildUrl('/auth/session'), {
      method: 'GET',
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
    })
  } catch {
    // The real request below will report the connectivity failure.
  }
  return readCookie(CSRF_COOKIE)
}

/**
 * @returns {Promise<any>}
 */
export async function request(
  path,
  { method = 'GET', params, body, signal, suppressAuthEvent = false } = {},
) {
  const url = buildUrl(path, params)
  const normalizedMethod = method.toUpperCase()
  const options = {
    method,
    signal,
    credentials: 'same-origin',
    headers: {
      Accept: 'application/json',
    },
  }

  if (body !== undefined) {
    options.headers['Content-Type'] = 'application/json'
    options.body = JSON.stringify(body)
  }

  if (!SAFE_METHODS.has(normalizedMethod)) {
    const csrfToken = await ensureCsrfToken()
    if (csrfToken) options.headers[CSRF_HEADER] = csrfToken
  }

  let response
  try {
    response = await fetch(url, options)
  } catch (err) {
    // Network error / server unreachable.
    const error = {
      status: 0,
      code: 'NETWORK_ERROR',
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
      code: typeof problem.code === 'string' ? problem.code : null,
      title: problem.title || problem.error || `Request failed (${response.status})`,
      detail: problem.detail || problem.message || '',
      fieldErrors: pickFieldErrors(problem),
      raw: data,
    }

    if (!suppressAuthEvent) {
      if (response.status === 401) {
        emitAuthEvent({ type: 'UNAUTHORIZED' })
      } else if (response.status === 403) {
        if (error.code === 'PASSWORD_CHANGE_REQUIRED') {
          emitAuthEvent({ type: 'PASSWORD_CHANGE_REQUIRED' })
        } else {
          emitAuthEvent({ type: 'FORBIDDEN', code: error.code, detail: error.detail })
        }
      }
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
