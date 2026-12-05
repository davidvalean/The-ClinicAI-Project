// Client-side checks with English messages. They mirror the backend rules in
// RegisterRequest / LoginRequest, so most mistakes are shown before anything is sent.

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const PHONE = /^\+?[0-9]{10,15}$/

export function normalizePhone(phone) {
  return phone.replace(/[\s.-]/g, '')
}

export function validateLogin({ email, password }) {
  const errors = {}
  if (!email.trim()) errors.email = 'Enter your email address.'
  else if (!EMAIL.test(email.trim())) errors.email = 'The email address is not valid.'
  if (!password) errors.password = 'Enter your password.'
  return errors
}

export function validateRegister({ firstName, lastName, email, phone, password, confirmPassword }) {
  const errors = {}
  if (!firstName.trim()) errors.firstName = 'Enter your first name.'
  else if (firstName.trim().length > 50) errors.firstName = 'The first name can have at most 50 characters.'
  if (!lastName.trim()) errors.lastName = 'Enter your last name.'
  else if (lastName.trim().length > 50) errors.lastName = 'The last name can have at most 50 characters.'
  if (!email.trim()) errors.email = 'Enter your email address.'
  else if (!EMAIL.test(email.trim()) || email.trim().length > 100) errors.email = 'The email address is not valid.'
  if (phone.trim() && !PHONE.test(normalizePhone(phone))) errors.phone = 'The number must have 10-15 digits, e.g. 0712345678.'
  if (password.length < 8) errors.password = 'The password must have at least 8 characters.'
  else if (password.length > 100) errors.password = 'The password can have at most 100 characters.'
  if (confirmPassword !== password) errors.confirmPassword = 'The passwords do not match.'
  return errors
}
