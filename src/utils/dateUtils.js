export function formatDateKey(date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

export function parseDateKey(dateKey) {
  const [year, month, day] = dateKey.split('-').map(Number)
  return new Date(year, month - 1, day)
}

export function getTodayKey() {
  return formatDateKey(new Date())
}

export function isSundayKey(dateKey) {
  return parseDateKey(dateKey).getDay() === 0
}

export function isPastDateKey(dateKey) {
  return dateKey < getTodayKey()
}

export function isDateSelectable(dateKey) {
  return !isPastDateKey(dateKey) && !isSundayKey(dateKey)
}

export function addDaysToKey(dateKey, days) {
  const date = parseDateKey(dateKey)
  date.setDate(date.getDate() + days)
  return formatDateKey(date)
}

export function getNextAvailableDateKey(startKey = getTodayKey()) {
  let cursor = startKey
  for (let i = 0; i < 14; i += 1) {
    if (isDateSelectable(cursor)) {
      return cursor
    }
    cursor = addDaysToKey(cursor, 1)
  }
  return startKey
}

export function formatReadableDate(dateKey) {
  return parseDateKey(dateKey).toLocaleDateString('en-US', {
    weekday: 'short',
    month: 'short',
    day: 'numeric',
    year: 'numeric',
  })
}

export function formatMonthYear(year, monthIndex) {
  return new Date(year, monthIndex, 1).toLocaleDateString('en-US', {
    month: 'long',
    year: 'numeric',
  })
}

export function buildMonthGrid(year, monthIndex) {
  const firstOfMonth = new Date(year, monthIndex, 1)
  const startWeekday = firstOfMonth.getDay()
  const daysInMonth = new Date(year, monthIndex + 1, 0).getDate()

  const cells = []
  for (let i = 0; i < startWeekday; i += 1) {
    cells.push(null)
  }

  for (let day = 1; day <= daysInMonth; day += 1) {
    const date = new Date(year, monthIndex, day)
    cells.push({
      day,
      dateKey: formatDateKey(date),
    })
  }

  while (cells.length % 7 !== 0) {
    cells.push(null)
  }

  return cells
}
