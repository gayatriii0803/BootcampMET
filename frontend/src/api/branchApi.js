import apiClient from './apiClient';

export const getBranchesApi = async ({ q = '', activeOnly = true } = {}) => {
  const params = { activeOnly };
  if (q) params.q = q;
  const response = await apiClient.get('/branches', { params });
  return response.data;
};

export const createBranchApi = async (payload) => {
  const response = await apiClient.post('/branches', payload);
  return response.data;
};

export const updateBranchApi = async (id, payload) => {
  const response = await apiClient.put(`/branches/${id}`, payload);
  return response.data;
};

export const deleteBranchApi = async (id) => {
  const response = await apiClient.delete(`/branches/${id}`);
  return response.data;
};

export const assignProviderToBranchApi = async (branchId, providerId) => {
  const response = await apiClient.patch(`/branches/${branchId}/assign-provider/${providerId}`);
  return response.data;
};
