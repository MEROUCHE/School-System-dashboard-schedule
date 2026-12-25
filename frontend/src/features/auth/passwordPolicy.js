export const PASSWORD_MIN_LENGTH = 12
export const PASSWORD_MAX_LENGTH = 128

/**
 * Mirrors the backend policy so users get prompt feedback.
 * Returns a message key (not text) or null when the password is valid.
 */
export function passwordPolicyIssue(username, password) {
  if (!password) return 'required'
  if (password.length < PASSWORD_MIN_LENGTH || password.length > PASSWORD_MAX_LENGTH) {
    return 'length'
  }
  if (/\s/.test(password)) return 'whitespace'
  const hasUpper = /[A-Z]/.test(password)
  const hasLower = /[a-z]/.test(password)
  const hasDigit = /\d/.test(password)
  const hasSymbol = /[^A-Za-z0-9]/.test(password)
  if (!(hasUpper && hasLower && hasDigit && hasSymbol)) return 'composition'
  if (
    username &&
    username.trim() &&
    password.toLowerCase().includes(username.trim().toLowerCase())
  ) {
    return 'username'
  }
  return null
}
