import apiClient from './apiClient';

export const getMyDependentsApi = async () => {
  const response = await apiClient.get('/dependents/my');
  return response.data;
};

export const createDependentApi = async (payload) => {
  const response = await apiClient.post('/dependents', payload);
  return response.data;
};

export const updateDependentApi = async (dependentId, payload) => {
  const response = await apiClient.put(`/dependents/${dependentId}`, payload);
  return response.data;
};

export const deleteDependentApi = async (dependentId) => {
  const response = await apiClient.delete(`/dependents/${dependentId}`);
  return response.data;
};
