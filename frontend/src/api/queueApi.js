import apiClient from './apiClient';

export const getMyQueueTrackingApi = async () => {
  const response = await apiClient.get('/queue/my');
  return response.data;
};

export const getAppointmentQueueApi = async (appointmentId) => {
  const response = await apiClient.get(`/queue/appointment/${appointmentId}`);
  return response.data;
};

export const getProviderQueueApi = async (date) => {
  const params = date ? { date } : {};
  const response = await apiClient.get('/queue/provider', { params });
  return response.data;
};

export const checkInAppointmentApi = async (appointmentId) => {
  const response = await apiClient.patch(`/queue/appointments/${appointmentId}/check-in`);
  return response.data;
};

export const completeAppointmentApi = async (appointmentId, payload = null) => {
  const response = await apiClient.patch(`/queue/appointments/${appointmentId}/complete`, payload);
  return response.data;
};

export const updateAppointmentStatusApi = async (appointmentId, status) => {
  const response = await apiClient.patch(`/queue/appointments/${appointmentId}/status`, { status });
  return response.data;
};

export const selfCheckInApi = async (appointmentId) => {
  const response = await apiClient.patch(`/queue/appointments/${appointmentId}/self-check-in`);
  return response.data;
};

export const getPublicQueueBoardApi = async (providerId, date) => {
  const params = { providerId };
  if (date) params.date = date;
  const response = await apiClient.get('/queue/public-board', { params });
  return response.data;
};

export const checkInByRefApi = async (bookingReference) => {
  const response = await apiClient.patch('/queue/check-in-by-ref', null, {
    params: { bookingReference },
  });
  return response.data;
};

export const createWalkInBookingApi = async (payload) => {
  const response = await apiClient.post('/queue/walk-in', payload);
  return response.data;
};

export const callNextCustomerApi = async (date) => {
  const params = date ? { date } : {};
  const response = await apiClient.post('/queue/call-next', null, { params });
  return response.data;
};

export const skipAppointmentApi = async (appointmentId) => {
  const response = await apiClient.patch(`/queue/appointments/${appointmentId}/skip`);
  return response.data;
};

export const qrScanCheckInApi = async (qrPayload) => {
  const response = await apiClient.post('/queue/qr-scan', { qrPayload });
  return response.data;
};

export const updateAppointmentPriorityApi = async (appointmentId, priority, note) => {
  const response = await apiClient.patch(`/queue/appointments/${appointmentId}/priority`, {
    priority,
    note,
  });
  return response.data;
};

export const toggleProviderQueuePauseApi = async (paused, message = '') => {
  const response = await apiClient.patch('/queue/provider/pause', { paused, message });
  return response.data;
};

export const kioskCheckInApi = async (payload) => {
  const response = await apiClient.post('/queue/kiosk-check-in', payload);
  return response.data;
};

export const transferQueueAppointmentApi = async (appointmentId, payload) => {
  const response = await apiClient.post(`/queue/appointments/${appointmentId}/transfer`, payload);
  return response.data;
};
