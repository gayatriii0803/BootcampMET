import { useMemo, useState } from 'react'
import { getServiceById } from '../data/services'
import { formatReadableDate } from '../utils/dateUtils'
import { DateCalendar } from './DateCalendar'
import { TimeSlotPicker } from './TimeSlotPicker'

const STATUS_FILTERS = [
  { id: 'all', label: 'All' },
  { id: 'confirmed', label: 'Confirmed' },
  { id: 'cancelled', label: 'Cancelled' },
]

function RescheduleModal({
  appointment,
  getBookedSlots,
  onClose,
  onSave,
}) {
  const service = getServiceById(appointment.serviceId)
  const [dateKey, setDateKey] = useState(appointment.dateKey)
  const [timeSlot, setTimeSlot] = useState(appointment.timeSlot)
  const [error, setError] = useState('')

  const bookedSlots = getBookedSlots(service.id, dateKey, appointment.id)

  const handleDateChange = (nextDateKey) => {
    setDateKey(nextDateKey)
    setError('')
    const nextBooked = getBookedSlots(service.id, nextDateKey, appointment.id)
    if (nextBooked.has(timeSlot)) {
      const firstOpen = service.slots.find((slot) => !nextBooked.has(slot)) ?? ''
      setTimeSlot(firstOpen)
    }
  }

  const handleSave = () => {
    if (!timeSlot) {
      setError('Please select an open time slot.')
      return
    }
    const result = onSave(appointment.id, dateKey, timeSlot)
    if (!result.ok) {
      setError(result.error)
      return
    }
    onClose()
  }

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="reschedule-title">
      <div className="modal-card">
        <div className="modal-header">
          <div>
            <p className="modal-eyebrow">{appointment.confirmationCode}</p>
            <h3 id="reschedule-title">Reschedule {service.name}</h3>
            <p className="modal-subtitle">
              {appointment.clientName} with {service.specialist}
            </p>
          </div>
          <button
            type="button"
            className="modal-close"
            onClick={onClose}
            aria-label="Close reschedule dialog"
          >
            ×
          </button>
        </div>

        <div className="modal-body">
          <DateCalendar selectedDateKey={dateKey} onSelectDate={handleDateChange} />
          <TimeSlotPicker
            slots={service.slots}
            bookedSlots={bookedSlots}
            selectedSlot={timeSlot}
            dateKey={dateKey}
            onSelectSlot={(slot) => {
              setTimeSlot(slot)
              setError('')
            }}
          />
        </div>

        {error && (
          <p className="field-error modal-error" role="alert">
            {error}
          </p>
        )}

        <div className="modal-footer">
          <button type="button" className="btn-secondary" onClick={onClose}>
            Keep original
          </button>
          <button type="button" className="btn-primary" onClick={handleSave}>
            Save new time
          </button>
        </div>
      </div>
    </div>
  )
}

export function AppointmentsList({
  appointments,
  stats,
  getBookedSlots,
  onReschedule,
  onCancel,
  onDelete,
  onClearCancelled,
  onGoToBooking,
}) {
  const [statusFilter, setStatusFilter] = useState('all')
  const [searchQuery, setSearchQuery] = useState('')
  const [reschedulingTarget, setReschedulingTarget] = useState(null)

  const filteredAppointments = useMemo(() => {
    const query = searchQuery.trim().toLowerCase()
    return [...appointments]
      .sort((a, b) => {
        if (a.dateKey !== b.dateKey) {
          return a.dateKey.localeCompare(b.dateKey)
        }
        return a.createdAt - b.createdAt
      })
      .filter((apt) => {
        if (statusFilter !== 'all' && apt.status !== statusFilter) return false
        if (!query) return true
        const service = getServiceById(apt.serviceId)
        return (
          apt.clientName.toLowerCase().includes(query) ||
          apt.confirmationCode.toLowerCase().includes(query) ||
          service.name.toLowerCase().includes(query) ||
          service.specialist.toLowerCase().includes(query)
        )
      })
  }, [appointments, statusFilter, searchQuery])

  const counts = {
    all: stats.total,
    confirmed: stats.confirmed,
    cancelled: stats.cancelled,
  }

  return (
    <section className="appointments-view" aria-label="Manage appointments">
      <div className="appointments-toolbar">
        <div className="filter-tabs" role="tablist" aria-label="Filter appointments by status">
          {STATUS_FILTERS.map((tab) => {
            const active = statusFilter === tab.id
            return (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={active}
                className={`filter-tab ${active ? 'is-active' : ''}`}
                onClick={() => setStatusFilter(tab.id)}
              >
                <span>{tab.label}</span>
                <span className="tab-count">{counts[tab.id]}</span>
              </button>
            )
          })}
        </div>

        <div className="appointments-toolbar-right">
          <label htmlFor="appointments-search" className="sr-only">
            Search appointments
          </label>
          <input
            id="appointments-search"
            type="search"
            className="search-input"
            placeholder="Search name, code, specialist..."
            value={searchQuery}
            onChange={(event) => setSearchQuery(event.target.value)}
          />
          {stats.cancelled > 0 && (
            <button
              type="button"
              className="btn-ghost btn-ghost-danger"
              onClick={onClearCancelled}
            >
              Clear cancelled
            </button>
          )}
        </div>
      </div>

      {filteredAppointments.length === 0 ? (
        <div className="empty-card">
          <h3>No appointments found</h3>
          <p>
            {appointments.length === 0
              ? 'You have no booked appointments yet.'
              : 'Try clearing your search or switching status filters.'}
          </p>
          <button type="button" className="btn-primary" onClick={onGoToBooking}>
            Book an appointment
          </button>
        </div>
      ) : (
        <ul className="appointments-grid">
          {filteredAppointments.map((apt) => {
            const service = getServiceById(apt.serviceId)
            const isCancelled = apt.status === 'cancelled'
            return (
              <li
                key={apt.id}
                className={`appointment-card ${isCancelled ? 'is-cancelled' : ''}`}
              >
                <div className="appointment-card-header">
                  <div>
                    <span className="confirmation-code">{apt.confirmationCode}</span>
                    <h3>{service.name}</h3>
                    <p className="appointment-specialist">
                      {service.specialist} · {service.duration} min · ${service.price}
                    </p>
                  </div>
                  <span
                    className={`status-pill ${
                      isCancelled ? 'status-cancelled' : 'status-confirmed'
                    }`}
                  >
                    {isCancelled ? 'Cancelled' : 'Confirmed'}
                  </span>
                </div>

                <div className="appointment-datetime">
                  <span>{formatReadableDate(apt.dateKey)}</span>
                  <span aria-hidden="true">·</span>
                  <strong>{apt.timeSlot}</strong>
                </div>

                <div className="appointment-client">
                  <p>
                    <strong>{apt.clientName}</strong>
                  </p>
                  <p className="client-contact">
                    {apt.clientEmail} · {apt.clientPhone}
                  </p>
                  {apt.notes && <p className="client-notes">“{apt.notes}”</p>}
                </div>

                <div className="appointment-actions">
                  {!isCancelled ? (
                    <>
                      <button
                        type="button"
                        className="btn-secondary"
                        onClick={() => setReschedulingTarget(apt)}
                      >
                        Reschedule
                      </button>
                      <button
                        type="button"
                        className="btn-ghost btn-ghost-danger"
                        onClick={() => onCancel(apt.id)}
                      >
                        Cancel
                      </button>
                    </>
                  ) : (
                    <>
                      <button
                        type="button"
                        className="btn-secondary"
                        onClick={() => setReschedulingTarget(apt)}
                      >
                        Rebook
                      </button>
                      <button
                        type="button"
                        className="btn-ghost btn-ghost-danger"
                        onClick={() => onDelete(apt.id)}
                      >
                        Remove
                      </button>
                    </>
                  )}
                </div>
              </li>
            )
          })}
        </ul>
      )}

      {reschedulingTarget && (
        <RescheduleModal
          appointment={reschedulingTarget}
          getBookedSlots={getBookedSlots}
          onClose={() => setReschedulingTarget(null)}
          onSave={onReschedule}
        />
      )}
    </section>
  )
}
