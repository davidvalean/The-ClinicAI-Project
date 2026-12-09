// Client-side checks with English messages. They mirror the backend rules in
// RegisterRequest / LoginRequest, so most mistakes are shown before anything is sent.

import { toIsoDate } from './dates'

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

export function validateRegister({ firstName, lastName, email, phone, birthDate, password, confirmPassword }) {
  const errors = {}
  if (!firstName.trim()) errors.firstName = 'Enter your first name.'
  else if (firstName.trim().length > 50) errors.firstName = 'The first name can have at most 50 characters.'
  if (!lastName.trim()) errors.lastName = 'Enter your last name.'
  else if (lastName.trim().length > 50) errors.lastName = 'The last name can have at most 50 characters.'
  if (!email.trim()) errors.email = 'Enter your email address.'
  else if (!EMAIL.test(email.trim()) || email.trim().length > 100) errors.email = 'The email address is not valid.'
  if (phone.trim() && !PHONE.test(normalizePhone(phone))) errors.phone = 'The number must have 10-15 digits, e.g. 0712345678.'
  const birthError = birthDateError(birthDate)
  if (birthError) errors.birthDate = birthError
  if (password.length < 8) errors.password = 'The password must have at least 8 characters.'
  else if (password.length > 100) errors.password = 'The password can have at most 100 characters.'
  if (confirmPassword !== password) errors.confirmPassword = 'The passwords do not match.'
  return errors
}

// ---------- birth date (patients and doctors must be at least 18; same rule as AgePolicy in the backend) ----------

export const MIN_AGE = 18
const MAX_AGE = 120

// "YYYY-MM-DD" of the day `years` years before `today` (29 February falls back to 28 February).
function yearsBefore(years, today) {
  const month = today.getMonth()
  let date = new Date(today.getFullYear() - years, month, today.getDate())
  if (date.getMonth() !== month) date = new Date(today.getFullYear() - years, month + 1, 0)
  return toIsoDate(date)
}

// The latest birth date that is 18 or older today, for the max attribute of the date input.
export function latestAdultBirthDate(today = new Date()) {
  return yearsBefore(MIN_AGE, today)
}

export function earliestBirthDate(today = new Date()) {
  return yearsBefore(MAX_AGE, today)
}

// birthDate is the "YYYY-MM-DD" value of an <input type="date">; ISO strings compare like dates.
// who: the subject of the age message ("You" on the register page, "The doctor" in the admin form).
export function birthDateError(birthDate, who = 'You', today = new Date()) {
  if (!birthDate) return 'Enter the date of birth.'
  if (birthDate > toIsoDate(today)) return 'The date of birth cannot be in the future.'
  if (birthDate > latestAdultBirthDate(today)) return `${who} must be at least ${MIN_AGE} years old.`
  if (birthDate < earliestBirthDate(today)) return 'The date of birth is not valid.'
  return undefined
}
