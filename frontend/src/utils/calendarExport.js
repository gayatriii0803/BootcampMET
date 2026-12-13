export function downloadAppointmentIcs(appt) {
  if (!appt?.slotDate || !appt?.startTime || !appt?.endTime) return;

  const formatIcsDateTime = (dateStr, timeStr) => {
    const cleanDate = dateStr.replace(/-/g, '');
    const parts = timeStr.split(':');
    const hh = (parts[0] || '00').padStart(2, '0');
    const mm = (parts[1] || '00').padStart(2, '0');
    return `${cleanDate}T${hh}${mm}00`;
  };

  const dtStart = formatIcsDateTime(appt.slotDate, appt.startTime);
  const dtEnd = formatIcsDateTime(appt.slotDate, appt.endTime);

  const icsContent = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//QueueFlow//Smart Appointment & Queue Management//EN',
    'BEGIN:VEVENT',
    `UID:${appt.bookingReference}@queueflow.app`,
    `DTSTART:${dtStart}`,
    `DTEND:${dtEnd}`,
    `SUMMARY:Appointment with ${appt.providerName} (Token #${appt.tokenNumber})`,
    `DESCRIPTION:Booking Reference: ${appt.bookingReference}\\nSpecialization: ${appt.specialization || ''}`,
    `LOCATION:${appt.clinicOrLocation || 'Main Center'}`,
    'END:VEVENT',
    'END:VCALENDAR',
  ].join('\r\n');

  const blob = new Blob([icsContent], { type: 'text/calendar;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `${appt.bookingReference || 'appointment'}.ics`;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}
