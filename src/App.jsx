import { useState } from 'react'
import './App.css'
import { AppointmentsList } from './components/AppointmentsList'
import { BookingSummary } from './components/BookingSummary'
import { DateCalendar } from './components/DateCalendar'
import { ServiceSelector } from './components/ServiceSelector'
import { TimeSlotPicker } from './components/TimeSlotPicker'
import { SERVICES, getServiceById } from './data/services'
import { useAppointments } from './hooks/useAppointments'
import { formatReadableDate, getNextAvailableDateKey } from './utils/dateUtils'

function BookingReceipt({ booking, onBookAnother, onViewAppointments }) {
  const service = getServiceById(booking.serviceId)

  return (
    <section className="receipt-card" aria-live="polite">
      <div className="receipt-icon" aria-hidden="true">
        ✓
      </div>
      <p className="receipt-code">Confirmation {booking.confirmationCode}</p>
      <h2>Appointment Confirmed</h2>
      <p className="receipt-subtitle">
        We&apos;ve reserved your visit with {service.specialist}.
      </p>

      <dl className="receipt-details">
        <div>
          <dt>Service</dt>
          <dd>{service.name}</dd>
        </div>
        <div>
          <dt>Date &amp; Time</dt>
          <dd>
            {formatReadableDate(booking.dateKey)} at {booking.timeSlot}
          </dd>
        </div>
        <div>
          <dt>Patient / Client</dt>
          <dd>{booking.clientName}</dd>
        </div>
        <div>
          <dt>Contact</dt>
          <dd>
            {booking.clientEmail} · {booking.clientPhone}
          </dd>
        </div>
      </dl>

      <div className="receipt-actions">
        <button type="button" className="btn-primary" onClick={onViewAppointments}>
          View My Appointments
        </button>
        <button type="button" className="btn-secondary" onClick={onBookAnother}>
          Book Another Visit
        </button>
      </div>
    </section>
  )
}

export function App() {
  const {
    appointments,
    stats,
    getBookedSlots,
    bookAppointment,
    rescheduleAppointment,
    cancelAppointment,
    deleteAppointment,
    clearCancelled,
  } = useAppointments()

  const [activeView, setActiveView] = useState('book')
  const [selectedServiceId, setSelectedServiceId] = useState(SERVICES[0].id)
  const [selectedDateKey, setSelectedDateKey] = useState(() => getNextAvailableDateKey())
  const [selectedSlot, setSelectedSlot] = useState(() => {
    const initialService = SERVICES[0]
    const booked = getBookedSlots(initialService.id, getNextAvailableDateKey())
    return initialService.slots.find((slot) => !booked.has(slot)) ?? ''
  })
  const [submitError, setSubmitError] = useState('')
  const [confirmedBooking, setConfirmedBooking] = useState(null)

  const selectedService = getServiceById(selectedServiceId)
  const bookedSlots = getBookedSlots(selectedService.id, selectedDateKey)

  const syncSlotSelection = (serviceId, dateKey, preferredSlot) => {
    const service = getServiceById(serviceId)
    const nextBooked = getBookedSlots(service.id, dateKey)
    if (
      preferredSlot &&
      service.slots.includes(preferredSlot) &&
      !nextBooked.has(preferredSlot)
    ) {
      setSelectedSlot(preferredSlot)
      return
    }
    const firstOpen = service.slots.find((slot) => !nextBooked.has(slot)) ?? ''
    setSelectedSlot(firstOpen)
  }

  const handleSelectService = (serviceId) => {
    setSelectedServiceId(serviceId)
    setSubmitError('')
    syncSlotSelection(serviceId, selectedDateKey, selectedSlot)
  }

  const handleSelectDate = (dateKey) => {
    setSelectedDateKey(dateKey)
    setSubmitError('')
    syncSlotSelection(selectedServiceId, dateKey, selectedSlot)
  }

  const handleConfirmBooking = (clientDetails) => {
    const result = bookAppointment({
      serviceId: selectedService.id,
      dateKey: selectedDateKey,
      timeSlot: selectedSlot,
      ...clientDetails,
    })

    if (!result.ok) {
      setSubmitError(result.error)
      return result
    }

    setSubmitError('')
    setConfirmedBooking(result.appointment)
    syncSlotSelection(selectedService.id, selectedDateKey, '')
    return result
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="topbar-inner">
          <div className="brand">
            <span className="brand-mark" aria-hidden="true">
              +
            </span>
            <div>
              <h1 className="brand-title">CarePoint</h1>
              <p className="brand-subtitle">Clinic &amp; Specialist Scheduling</p>
            </div>
          </div>

          <nav className="view-nav" aria-label="Primary navigation">
            <button
              type="button"
              className={`nav-btn ${activeView === 'book' ? 'is-active' : ''}`}
              onClick={() => {
                setActiveView('book')
                setConfirmedBooking(null)
              }}
            >
              Book Appointment
            </button>
            <button
              type="button"
              className={`nav-btn ${activeView === 'appointments' ? 'is-active' : ''}`}
              onClick={() => setActiveView('appointments')}
            >
              <span>My Appointments</span>
              <span className="nav-badge">{stats.confirmed}</span>
            </button>
          </nav>
        </div>
      </header>

      <main className="main-container">
        {activeView === 'book' ? (
          confirmedBooking ? (
            <BookingReceipt
              booking={confirmedBooking}
              onBookAnother={() => setConfirmedBooking(null)}
              onViewAppointments={() => {
                setConfirmedBooking(null)
                setActiveView('appointments')
              }}
            />
          ) : (
            <div className="booking-layout">
              <div className="booking-steps">
                <ServiceSelector
                  services={SERVICES}
                  selectedServiceId={selectedServiceId}
                  onSelect={handleSelectService}
                />

                <section className="booking-section" aria-labelledby="datetime-step-heading">
                  <div className="section-heading">
                    <span className="step-pill">Step 2</span>
                    <div>
                      <h2 id="datetime-step-heading">Pick a date &amp; time</h2>
                      <p>Real-time slot availability updates per specialist.</p>
                    </div>
                  </div>

                  <div className="datetime-grid">
                    <DateCalendar
                      selectedDateKey={selectedDateKey}
                      onSelectDate={handleSelectDate}
                    />
                    <TimeSlotPicker
                      slots={selectedService.slots}
                      bookedSlots={bookedSlots}
                      selectedSlot={selectedSlot}
                      dateKey={selectedDateKey}
                      onSelectSlot={(slot) => {
                        setSelectedSlot(slot)
                        setSubmitError('')
                      }}
                    />
                  </div>
                </section>
              </div>

              <BookingSummary
                service={selectedService}
                dateKey={selectedDateKey}
                selectedSlot={selectedSlot}
                onConfirm={handleConfirmBooking}
                submitError={submitError}
              />
            </div>
          )
        ) : (
          <AppointmentsList
            appointments={appointments}
            stats={stats}
            getBookedSlots={getBookedSlots}
            onReschedule={rescheduleAppointment}
            onCancel={cancelAppointment}
            onDelete={deleteAppointment}
            onClearCancelled={clearCancelled}
            onGoToBooking={() => setActiveView('book')}
          />
        )}
      </main>
    </div>
  )
}

export default App
