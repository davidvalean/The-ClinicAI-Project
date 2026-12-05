// Client-side checks with Romanian messages. They mirror the backend rules in
// RegisterRequest / LoginRequest, so most mistakes are shown before anything is sent.

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const PHONE = /^\+?[0-9]{10,15}$/

export function normalizePhone(phone) {
  return phone.replace(/[\s.-]/g, '')
}

export function validateLogin({ email, password }) {
  const errors = {}
  if (!email.trim()) errors.email = 'Introdu adresa de email.'
  else if (!EMAIL.test(email.trim())) errors.email = 'Adresa de email nu este validă.'
  if (!password) errors.password = 'Introdu parola.'
  return errors
}

export function validateRegister({ firstName, lastName, email, phone, password, confirmPassword }) {
  const errors = {}
  if (!firstName.trim()) errors.firstName = 'Introdu prenumele.'
  else if (firstName.trim().length > 50) errors.firstName = 'Prenumele poate avea cel mult 50 de caractere.'
  if (!lastName.trim()) errors.lastName = 'Introdu numele.'
  else if (lastName.trim().length > 50) errors.lastName = 'Numele poate avea cel mult 50 de caractere.'
  if (!email.trim()) errors.email = 'Introdu adresa de email.'
  else if (!EMAIL.test(email.trim()) || email.trim().length > 100) errors.email = 'Adresa de email nu este validă.'
  if (phone.trim() && !PHONE.test(normalizePhone(phone))) errors.phone = 'Numărul trebuie să aibă 10-15 cifre, de ex. 0712345678.'
  if (password.length < 8) errors.password = 'Parola trebuie să aibă cel puțin 8 caractere.'
  else if (password.length > 100) errors.password = 'Parola poate avea cel mult 100 de caractere.'
  if (confirmPassword !== password) errors.confirmPassword = 'Parolele nu coincid.'
  return errors
}
