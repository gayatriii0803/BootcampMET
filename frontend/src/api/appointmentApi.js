import apiClient from './apiClient';

export const bookAppointmentApi = async (payload) => {
  const response = await apiClient.post('/appointments', payload);
  return response.data;
};

export const bookRecurringAppointmentsApi = async (payload) => {
  const response = await apiClient.post('/appointments/recurring', payload);
  return response.data;
};

export const getMyAppointmentsApi = async (status) => {
  const params = status ? { status } : {};
  const response = await apiClient.get('/appointments/my', { params });
  return response.data;
};

export const getProviderAppointmentsApi = async ({ date, status } = {}) => {
  const params = {};
  if (date) params.date = date;
  if (status) params.status = status;
  const response = await apiClient.get('/appointments/provider', { params });
  return response.data;
};

export const getAppointmentByIdApi = async (id) => {
  const response = await apiClient.get(`/appointments/${id}`);
  return response.data;
};

export const cancelAppointmentApi = async (id) => {
  const response = await apiClient.patch(`/appointments/${id}/cancel`);
  return response.data;
};

export const rescheduleAppointmentApi = async (id, newTimeSlotId) => {
  const response = await apiClient.patch(`/appointments/${id}/reschedule`, { newTimeSlotId });
  return response.data;
};

export const getLeaveAlternativesApi = async (id) => {
  const response = await apiClient.get(`/appointments/${id}/leave-alternatives`);
  return response.data;
};

export const downloadAppointmentReceiptPdfApi = async (appointmentId, bookingReference) => {
  const response = await apiClient.get(`/appointments/${appointmentId}/receipt.pdf`, {
    responseType: 'blob',
  });
  const blob = new Blob([response.data], { type: 'application/pdf' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `QueueFlow-Receipt-${bookingReference || appointmentId}.pdf`;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
};

export const resendConfirmationEmailApi = async (appointmentId) => {
  const response = await apiClient.post(`/appointments/${appointmentId}/resend-email`);
  return response.data;
};
