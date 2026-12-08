// Date helpers. The backend sends local times without a time zone ("2026-12-07T09:00:00"),
// which the browser reads as local time, the same clock the clinic uses.

const DAY_NAMES = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY']

// "2026-12-07" for the given day in local time (toISOString would shift it to UTC).
export function toIsoDate(date) {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

// The next `count` days, starting today, at midnight.
export function nextDays(count, from = new Date()) {
  const start = new Date(from.getFullYear(), from.getMonth(), from.getDate())
  return Array.from({ length: count }, (_, index) => new Date(start.getFullYear(), start.getMonth(), start.getDate() + index))
}

// Java DayOfWeek name ("MONDAY") of a date, to match the doctor's schedule.
export function dayOfWeekName(date) {
  return DAY_NAMES[date.getDay()]
}

export function parseDateTime(value) {
  return new Date(value)
}

// "09:30"
export function formatTime(value) {
  return parseDateTime(value).toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' })
}

// "Monday, 7 December 2026"
export function formatLongDate(value) {
  return parseDateTime(value).toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })
}

// "Mon" / "7" / "Dec" pieces for small date chips and calendar tiles.
export function dateParts(value) {
  const date = parseDateTime(value)
  return {
    weekday: date.toLocaleDateString('en-GB', { weekday: 'short' }),
    day: date.getDate(),
    month: date.toLocaleDateString('en-GB', { month: 'short' }),
  }
}

// "3 decembrie 2026" (Romanian, used by the reviews)
export function formatDateRo(value) {
  return parseDateTime(value).toLocaleDateString('ro-RO', { day: 'numeric', month: 'long', year: 'numeric' })
}

// "09:00:00" -> "09:00"
export function shortTime(localTime) {
  return String(localTime ?? '').slice(0, 5)
}

export function hoursUntil(value, now = new Date()) {
  return (parseDateTime(value).getTime() - now.getTime()) / 3_600_000
}
