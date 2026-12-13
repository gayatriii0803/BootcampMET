import { ChevronLeft, ChevronRight } from 'lucide-react';

const WEEKDAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
const MONTHS = [
  'January',
  'February',
  'March',
  'April',
  'May',
  'June',
  'July',
  'August',
  'September',
  'October',
  'November',
  'December',
];

export default function AvailabilityCalendar({
  year,
  month,
  days = [],
  selectedDate,
  onSelectDate,
  onMonthChange,
  loading = false,
}) {
  const firstDayOfWeek = new Date(year, month - 1, 1).getDay();
  const leadingBlanks = Array.from({ length: firstDayOfWeek });

  const handlePrev = () => {
    const prevMonth = month === 1 ? 12 : month - 1;
    const prevYear = month === 1 ? year - 1 : year;
    onMonthChange(prevYear, prevMonth);
  };

  const handleNext = () => {
    const nextMonth = month === 12 ? 1 : month + 1;
    const nextYear = month === 12 ? year + 1 : year;
    onMonthChange(nextYear, nextMonth);
  };

  const handleToday = () => {
    const now = new Date();
    onMonthChange(now.getFullYear(), now.getMonth() + 1);
  };

  return (
    <div className="calendar-widget">
      <div className="calendar-header">
        <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
          <h3 className="edoc-panel-title">
            {MONTHS[month - 1]} {year}
          </h3>
          {loading && (
            <span className="text-muted" style={{ fontSize: '0.8rem' }}>
              Syncing...
            </span>
          )}
        </div>
        <div style={{ display: 'flex', gap: '6px' }}>
          <button type="button" className="btn btn-outline btn-sm" onClick={handlePrev}>
            <ChevronLeft size={15} />
          </button>
          <button type="button" className="btn btn-soft-primary btn-sm" onClick={handleToday}>
            Today
          </button>
          <button type="button" className="btn btn-outline btn-sm" onClick={handleNext}>
            <ChevronRight size={15} />
          </button>
        </div>
      </div>

      <div className="calendar-legend">
        <span className="legend-pill">
          <span className="cal-dot cal-dot-available" /> Available
        </span>
        <span className="legend-pill">
          <span className="cal-dot cal-dot-limited" /> Limited
        </span>
        <span className="legend-pill">
          <span className="cal-dot cal-dot-full" /> Fully Booked
        </span>
        <span className="legend-pill">
          <span className="cal-dot cal-dot-unavailable" /> Unavailable / Holiday
        </span>
        <span className="legend-pill">
          <span className="cal-dot cal-dot-selected" /> Selected
        </span>
      </div>

      <div className="calendar-grid-weekdays">
        {WEEKDAYS.map((wd) => (
          <div key={wd} className="calendar-weekday">
            {wd}
          </div>
        ))}
      </div>

      <div className="calendar-grid-days">
        {leadingBlanks.map((_, idx) => (
          <div key={`blank-${idx}`} className="cal-day-empty" />
        ))}

        {days.map((day) => {
          const isSelected = selectedDate === day.date;
          const dayNumber = Number(String(day.date).split('-')[2]);
          const stateClass =
            day.dayState === 'AVAILABLE'
              ? 'cal-day-available'
              : day.dayState === 'LIMITED'
              ? 'cal-day-limited'
              : day.dayState === 'FULL'
              ? 'cal-day-full'
              : 'cal-day-unavailable';

          const subText =
            day.holiday
              ? 'Holiday'
              : day.dayState === 'AVAILABLE'
              ? `${day.availableSlots} open`
              : day.dayState === 'LIMITED'
              ? `${day.remainingCapacity} left`
              : day.dayState === 'FULL'
              ? 'Full'
              : !day.workingDay
              ? 'Off'
              : 'Closed';

          return (
            <button
              key={day.date}
              type="button"
              onClick={() => onSelectDate(day)}
              title={`${day.date} — ${day.statusReason || subText}`}
              className={`cal-day-cell ${stateClass} ${isSelected ? 'cal-day-selected' : ''}`}
            >
              <span className="cal-day-num">{dayNumber}</span>
              <span className="cal-day-sub">{subText}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
