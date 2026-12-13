import apiClient from './apiClient';

export const getAppointmentCalendarLinksApi = async (appointmentId) => {
  const response = await apiClient.get(`/calendar/appointments/${appointmentId}/links`);
  return response.data;
};

export const downloadBackendIcsApi = async (appointmentId, bookingReference) => {
  const response = await apiClient.get(`/calendar/appointments/${appointmentId}/ics`, {
    responseType: 'blob',
  });
  const blob = new Blob([response.data], { type: 'text/calendar;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `QueueFlow-${bookingReference || appointmentId}.ics`;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
};
