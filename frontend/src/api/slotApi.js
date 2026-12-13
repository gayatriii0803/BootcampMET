import apiClient from './apiClient';

export const getSlotByIdApi = async (slotId) => {
  const response = await apiClient.get(`/slots/${slotId}`);
  return response.data;
};

export const getSlotsByProviderApi = async (providerId, date) => {
  const params = date ? { date } : {};
  const response = await apiClient.get(`/slots/provider/${providerId}`, { params });
  return response.data;
};

export const getMySlotsApi = async (date) => {
  const params = date ? { date } : {};
  const response = await apiClient.get('/slots/my', { params });
  return response.data;
};

export const createSlotApi = async (payload) => {
  const response = await apiClient.post('/slots', payload);
  return response.data;
};

export const generateSlotsApi = async (payload) => {
  const response = await apiClient.post('/slots/generate', payload);
  return response.data;
};

export const updateSlotStatusApi = async (slotId, status) => {
  const response = await apiClient.patch(`/slots/${slotId}/status`, { status });
  return response.data;
};

export const deleteSlotApi = async (slotId) => {
  const response = await apiClient.delete(`/slots/${slotId}`);
  return response.data;
};

export const getProviderCalendarApi = async (providerId, year, month) => {
  const params = {};
  if (year) params.year = year;
  if (month) params.month = month;
  const response = await apiClient.get(`/slots/provider/${providerId}/calendar`, { params });
  return response.data;
};

export const generateScheduleRangeApi = async (payload) => {
  const response = await apiClient.post('/slots/generate-schedule', payload);
  return response.data;
};
