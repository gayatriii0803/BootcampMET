import { groupSlotsByPeriod } from '../data/services'
import { formatReadableDate } from '../utils/dateUtils'

export function TimeSlotPicker({
  slots,
  bookedSlots,
  selectedSlot,
  dateKey,
  onSelectSlot,
}) {
  const groups = groupSlotsByPeriod(slots)
  const availableCount = slots.filter((slot) => !bookedSlots.has(slot)).length

  return (
    <div className="slots-card">
      <div className="slots-header">
        <div>
          <h3>Available Times</h3>
          <p className="slots-date">{formatReadableDate(dateKey)}</p>
        </div>
        <span className="slots-count-badge">
          {availableCount} {availableCount === 1 ? 'slot' : 'slots'} open
        </span>
      </div>

      {availableCount === 0 ? (
        <div className="slots-empty">
          All time slots are booked for this date. Please pick another day.
        </div>
      ) : (
        <div className="slots-groups">
          {groups.map((group) => (
            <div key={group.label} className="slot-group">
              <p className="slot-period-label">{group.label}</p>
              <div className="slot-grid">
                {group.slots.map((slot) => {
                  const isBooked = bookedSlots.has(slot)
                  const isSelected = selectedSlot === slot && !isBooked
                  return (
                    <button
                      key={slot}
                      type="button"
                      disabled={isBooked}
                      className={[
                        'slot-btn',
                        isSelected ? 'is-selected' : '',
                        isBooked ? 'is-booked' : '',
                      ]
                        .filter(Boolean)
                        .join(' ')}
                      onClick={() => onSelectSlot(slot)}
                      aria-pressed={isSelected}
                    >
                      <span>{slot}</span>
                      {isBooked && <small>Booked</small>}
                    </button>
                  )
                })}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  )
}
