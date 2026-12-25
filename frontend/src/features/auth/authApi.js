import { request } from '../../lib/apiClient'

export function fetchSession() {
  return request('/auth/session', { suppressAuthEvent: true })
}

export function loginRequest(username, password) {
  return request('/auth/login', {
    method: 'POST',
    body: { username, password },
    suppressAuthEvent: true,
  })
}

export function logoutRequest() {
  return request('/auth/logout', { method: 'POST' })
}

export function changePasswordRequest(currentPassword, newPassword) {
  return request('/auth/change-password', {
    method: 'POST',
    body: { currentPassword, newPassword },
  })
}
