import apiClient from './apiClient';

export const getProvidersApi = async ({ q = '', department = '', branchId = '', availableOnly = false } = {}) => {
  const params = {};
  if (q) params.q = q;
  if (department) params.department = department;
  if (branchId) params.branchId = branchId;
  if (availableOnly) params.availableOnly = true;
  const response = await apiClient.get('/providers', { params });
  return response.data;
};

export const getDepartmentsApi = async () => {
  const response = await apiClient.get('/providers/departments');
  return response.data;
};

export const getProviderByIdApi = async (providerId) => {
  const response = await apiClient.get(`/providers/${providerId}`);
  return response.data;
};

export const getMyProviderProfileApi = async () => {
  const response = await apiClient.get('/providers/me');
  return response.data;
};

export const updateMyProviderProfileApi = async (payload) => {
  const response = await apiClient.put('/providers/me', payload);
  return response.data;
};

export const addProviderBreakApi = async (payload) => {
  const response = await apiClient.post('/providers/me/breaks', payload);
  return response.data;
};

export const deleteProviderBreakApi = async (breakId) => {
  const response = await apiClient.delete(`/providers/me/breaks/${breakId}`);
  return response.data;
};

export const addProviderHolidayApi = async (payload) => {
  const response = await apiClient.post('/providers/me/holidays', payload);
  return response.data;
};

export const deleteProviderHolidayApi = async (holidayId) => {
  const response = await apiClient.delete(`/providers/me/holidays/${holidayId}`);
  return response.data;
};

export const getMyLeavesApi = async () => {
  const response = await apiClient.get('/providers/me/leaves');
  return response.data;
};

export const applyProviderLeaveApi = async (payload) => {
  const response = await apiClient.post('/providers/me/leaves', payload);
  return response.data;
};

export const cancelProviderLeaveApi = async (leaveId) => {
  const response = await apiClient.delete(`/providers/me/leaves/${leaveId}`);
  return response.data;
};

export const getProviderServicesApi = async (providerId) => {
  const response = await apiClient.get(`/providers/${providerId}/services`);
  return response.data;
};

export const getMyServicesApi = async () => {
  const response = await apiClient.get('/providers/me/services');
  return response.data;
};

export const addServiceOfferingApi = async (payload) => {
  const response = await apiClient.post('/providers/me/services', payload);
  return response.data;
};

export const updateServiceOfferingApi = async (serviceId, payload) => {
  const response = await apiClient.put(`/providers/me/services/${serviceId}`, payload);
  return response.data;
};

export const toggleServiceOfferingApi = async (serviceId, isActive) => {
  const response = await apiClient.patch(`/providers/me/services/${serviceId}/status`, { isActive });
  return response.data;
};
