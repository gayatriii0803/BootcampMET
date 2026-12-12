import { useState } from 'react'
import { formatReadableDate } from '../utils/dateUtils'

const INITIAL_FORM = {
  clientName: '',
  clientEmail: '',
  clientPhone: '',
  notes: '',
}

function validateForm(values, selectedSlot) {
  const errors = {}
  if (!selectedSlot) {
    errors.slot = 'Please choose an available time slot first.'
  }
  if (!values.clientName.trim()) {
    errors.clientName = 'Full name is required.'
  }
  const email = values.clientEmail.trim()
  if (!email) {
    errors.clientEmail = 'Email address is required.'
  } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    errors.clientEmail = 'Enter a valid email address.'
  }
  if (!values.clientPhone.trim()) {
    errors.clientPhone = 'Phone number is required.'
  }
  return errors
}

export function BookingSummary({
  service,
  dateKey,
  selectedSlot,
  onConfirm,
  submitError,
}) {
  const [form, setForm] = useState(INITIAL_FORM)
  const [errors, setErrors] = useState({})

  const handleChange = (field) => (event) => {
    const value = event.target.value
    setForm((prev) => ({ ...prev, [field]: value }))
    if (errors[field]) {
      setErrors((prev) => ({ ...prev, [field]: undefined }))
    }
  }

  const handleSubmit = (event) => {
    event.preventDefault()
    const nextErrors = validateForm(form, selectedSlot)
    if (Object.keys(nextErrors).length > 0) {
      setErrors(nextErrors)
      return
    }

    const result = onConfirm(form)
    if (result?.ok) {
      setForm(INITIAL_FORM)
      setErrors({})
    }
  }

  return (
    <aside className="summary-panel" aria-label="Booking summary and client details">
      <div className="summary-card">
        <div className="summary-header">
          <span className="step-pill">Step 3</span>
          <h2>Confirm your booking</h2>
        </div>

        <dl className="summary-details">
          <div>
            <dt>Service</dt>
            <dd>{service.name}</dd>
          </div>
          <div>
            <dt>Specialist</dt>
            <dd>{service.specialist}</dd>
          </div>
          <div>
            <dt>Date</dt>
            <dd>{formatReadableDate(dateKey)}</dd>
          </div>
          <div>
            <dt>Time</dt>
            <dd className={selectedSlot ? '' : 'text-muted'}>
              {selectedSlot || 'Select a time slot'}
            </dd>
          </div>
          <div>
            <dt>Duration</dt>
            <dd>{service.duration} min</dd>
          </div>
          <div className="summary-total">
            <dt>Consultation Fee</dt>
            <dd>${service.price}</dd>
          </div>
        </dl>

        {errors.slot && !selectedSlot && (
          <p className="field-error" role="alert">
            {errors.slot}
          </p>
        )}
        {submitError && (
          <p className="field-error" role="alert">
            {submitError}
          </p>
        )}

        <form className="booking-form" onSubmit={handleSubmit} noValidate>
          <div className="form-field">
            <label htmlFor="client-name">Full name</label>
            <input
              id="client-name"
              type="text"
              placeholder="Alex Morgan"
              value={form.clientName}
              onChange={handleChange('clientName')}
              aria-invalid={Boolean(errors.clientName)}
            />
            {errors.clientName && (
              <span className="field-error">{errors.clientName}</span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="client-email">Email address</label>
            <input
              id="client-email"
              type="email"
              placeholder="alex@example.com"
              value={form.clientEmail}
              onChange={handleChange('clientEmail')}
              aria-invalid={Boolean(errors.clientEmail)}
            />
            {errors.clientEmail && (
              <span className="field-error">{errors.clientEmail}</span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="client-phone">Phone number</label>
            <input
              id="client-phone"
              type="tel"
              placeholder="(555) 123-4567"
              value={form.clientPhone}
              onChange={handleChange('clientPhone')}
              aria-invalid={Boolean(errors.clientPhone)}
            />
            {errors.clientPhone && (
              <span className="field-error">{errors.clientPhone}</span>
            )}
          </div>

          <div className="form-field">
            <label htmlFor="client-notes">
              Notes <span className="optional-tag">(optional)</span>
            </label>
            <textarea
              id="client-notes"
              rows={2}
              placeholder="Symptoms, questions, or preferences..."
              value={form.notes}
              onChange={handleChange('notes')}
              maxLength={240}
            />
          </div>

          <button type="submit" className="btn-primary btn-full">
            Confirm Appointment
          </button>
        </form>
      </div>
    </aside>
  )
}
