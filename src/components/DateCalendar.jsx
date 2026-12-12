import { useMemo, useState } from 'react'
import {
  buildMonthGrid,
  formatMonthYear,
  getTodayKey,
  isDateSelectable,
  parseDateKey,
} from '../utils/dateUtils'

const WEEKDAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']

export function DateCalendar({ selectedDateKey, onSelectDate }) {
  const initialDate = parseDateKey(selectedDateKey)
  const [viewMonth, setViewMonth] = useState({
    year: initialDate.getFullYear(),
    month: initialDate.getMonth(),
  })

  const todayKey = getTodayKey()
  const todayDate = parseDateKey(todayKey)
  const isAtCurrentMonth =
    viewMonth.year === todayDate.getFullYear() &&
    viewMonth.month === todayDate.getMonth()

  const cells = useMemo(
    () => buildMonthGrid(viewMonth.year, viewMonth.month),
    [viewMonth.year, viewMonth.month],
  )

  const goToPreviousMonth = () => {
    if (isAtCurrentMonth) return
    setViewMonth((prev) => {
      if (prev.month === 0) {
        return { year: prev.year - 1, month: 11 }
      }
      return { year: prev.year, month: prev.month - 1 }
    })
  }

  const goToNextMonth = () => {
    setViewMonth((prev) => {
      if (prev.month === 11) {
        return { year: prev.year + 1, month: 0 }
      }
      return { year: prev.year, month: prev.month + 1 }
    })
  }

  return (
    <div className="calendar-card">
      <div className="calendar-header">
        <button
          type="button"
          className="calendar-nav-btn"
          onClick={goToPreviousMonth}
          disabled={isAtCurrentMonth}
          aria-label="Previous month"
        >
          ‹
        </button>
        <span className="calendar-month-label">
          {formatMonthYear(viewMonth.year, viewMonth.month)}
        </span>
        <button
          type="button"
          className="calendar-nav-btn"
          onClick={goToNextMonth}
          aria-label="Next month"
        >
          ›
        </button>
      </div>

      <div className="calendar-weekdays" aria-hidden="true">
        {WEEKDAYS.map((day) => (
          <span key={day}>{day}</span>
        ))}
      </div>

      <div className="calendar-grid" role="grid" aria-label="Choose appointment date">
        {cells.map((cell, index) => {
          if (!cell) {
            return <span key={`empty-${index}`} className="calendar-empty" />
          }

          const selectable = isDateSelectable(cell.dateKey)
          const isSelected = cell.dateKey === selectedDateKey
          const isToday = cell.dateKey === todayKey

          return (
            <button
              key={cell.dateKey}
              type="button"
              className={[
                'calendar-day',
                isSelected ? 'is-selected' : '',
                isToday ? 'is-today' : '',
              ]
                .filter(Boolean)
                .join(' ')}
              disabled={!selectable}
              onClick={() => onSelectDate(cell.dateKey)}
              aria-pressed={isSelected}
              aria-label={cell.dateKey}
            >
              {cell.day}
            </button>
          )
        })}
      </div>

      <p className="calendar-note">Clinic open Monday – Saturday (closed Sundays).</p>
    </div>
  )
}
