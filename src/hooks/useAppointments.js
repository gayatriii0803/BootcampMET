import { useEffect, useMemo, useState } from 'react'
import { getServiceById } from '../data/services'
import { addDaysToKey, getNextAvailableDateKey, getTodayKey } from '../utils/dateUtils'

const STORAGE_KEY = 'carepoint_appointments_v1'

function createConfirmationCode() {
  const digits = Math.floor(1000 + Math.random() * 9000)
  return `APT-${digits}`
}

function createId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `apt-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`
}

function buildSeedAppointments() {
  const firstOpenDay = getNextAvailableDateKey(addDaysToKey(getTodayKey(), 1))
  const secondOpenDay = getNextAvailableDateKey(addDaysToKey(firstOpenDay, 1))

  return [
    {
      id: 'seed-apt-1',
      confirmationCode: 'APT-2048',
      serviceId: 'general-consult',
      dateKey: firstOpenDay,
      timeSlot: '10:00 AM',
      clientName: 'Jordan Alvarez',
      clientEmail: 'jordan.alvarez@example.com',
      clientPhone: '(555) 234-8910',
      notes: 'Annual wellness follow-up',
      status: 'confirmed',
      createdAt: Date.now() - 86400000,
    },
    {
      id: 'seed-apt-2',
      confirmationCode: 'APT-3194',
      serviceId: 'dental-checkup',
      dateKey: secondOpenDay,
      timeSlot: '02:30 PM',
      clientName: 'Priya Nair',
      clientEmail: 'priya.nair@example.com',
      clientPhone: '(555) 891-4420',
      notes: 'Routine 6-month cleaning',
      status: 'confirmed',
      createdAt: Date.now() - 43200000,
    },
  ]
}

function normalizeAppointment(item) {
  if (!item || typeof item !== 'object') return null
  if (!item.serviceId || !item.dateKey || !item.timeSlot || !item.clientName) {
    return null
  }
  return {
    id: typeof item.id === 'string' && item.id ? item.id : createId(),
    confirmationCode:
      typeof item.confirmationCode === 'string' && item.confirmationCode
        ? item.confirmationCode
        : createConfirmationCode(),
    serviceId: item.serviceId,
    dateKey: item.dateKey,
    timeSlot: item.timeSlot,
    clientName: String(item.clientName).trim(),
    clientEmail: String(item.clientEmail ?? '').trim(),
    clientPhone: String(item.clientPhone ?? '').trim(),
    notes: String(item.notes ?? '').trim(),
    status: item.status === 'cancelled' ? 'cancelled' : 'confirmed',
    createdAt: typeof item.createdAt === 'number' ? item.createdAt : Date.now(),
  }
}

function loadInitialAppointments() {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (raw === null) {
      return buildSeedAppointments()
    }
    const parsed = JSON.parse(raw)
    if (!Array.isArray(parsed)) {
      return []
    }
    return parsed.map(normalizeAppointment).filter(Boolean)
  } catch {
    return buildSeedAppointments()
  }
}

export function useAppointments() {
  const [appointments, setAppointments] = useState(loadInitialAppointments)

  useEffect(() => {
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(appointments))
    } catch {
      // Ignore storage quota or private-browsing errors gracefully.
    }
  }, [appointments])

  const getBookedSlots = (serviceId, dateKey, excludeAppointmentId = null) => {
    const booked = new Set()
    for (const apt of appointments) {
      if (
        apt.status === 'confirmed' &&
        apt.serviceId === serviceId &&
        apt.dateKey === dateKey &&
        apt.id !== excludeAppointmentId
      ) {
        booked.add(apt.timeSlot)
      }
    }
    return booked
  }

  const bookAppointment = (payload) => {
    const service = getServiceById(payload.serviceId)
    const bookedSlots = getBookedSlots(service.id, payload.dateKey)

    if (bookedSlots.has(payload.timeSlot)) {
      return { ok: false, error: 'This time slot was just booked. Please choose another.' }
    }

    const newAppointment = {
      id: createId(),
      confirmationCode: createConfirmationCode(),
      serviceId: service.id,
      dateKey: payload.dateKey,
      timeSlot: payload.timeSlot,
      clientName: payload.clientName.trim(),
      clientEmail: payload.clientEmail.trim(),
      clientPhone: payload.clientPhone.trim(),
      notes: payload.notes.trim(),
      status: 'confirmed',
      createdAt: Date.now(),
    }

    setAppointments((prev) => [newAppointment, ...prev])
    return { ok: true, appointment: newAppointment }
  }

  const rescheduleAppointment = (id, newDateKey, newTimeSlot) => {
    const target = appointments.find((apt) => apt.id === id)
    if (!target) {
      return { ok: false, error: 'Appointment not found.' }
    }

    const bookedSlots = getBookedSlots(target.serviceId, newDateKey, id)
    if (bookedSlots.has(newTimeSlot)) {
      return { ok: false, error: 'That time slot is already booked.' }
    }

    setAppointments((prev) =>
      prev.map((apt) =>
        apt.id === id
          ? {
              ...apt,
              dateKey: newDateKey,
              timeSlot: newTimeSlot,
              status: 'confirmed',
            }
          : apt,
      ),
    )

    return { ok: true }
  }

  const cancelAppointment = (id) => {
    setAppointments((prev) =>
      prev.map((apt) =>
        apt.id === id ? { ...apt, status: 'cancelled' } : apt,
      ),
    )
  }

  const deleteAppointment = (id) => {
    setAppointments((prev) => prev.filter((apt) => apt.id !== id))
  }

  const clearCancelled = () => {
    setAppointments((prev) => prev.filter((apt) => apt.status !== 'cancelled'))
  }

  const stats = useMemo(() => {
    const confirmed = appointments.filter((apt) => apt.status === 'confirmed').length
    const cancelled = appointments.length - confirmed
    return {
      total: appointments.length,
      confirmed,
      cancelled,
    }
  }, [appointments])

  return {
    appointments,
    stats,
    getBookedSlots,
    bookAppointment,
    rescheduleAppointment,
    cancelAppointment,
    deleteAppointment,
    clearCancelled,
  }
}
