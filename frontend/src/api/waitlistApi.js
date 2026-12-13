import apiClient from './apiClient';

export const joinWaitlistApi = async (payload) => {
  const response = await apiClient.post('/waitlist', payload);
  return response.data;
};

export const getMyWaitlistApi = async () => {
  const response = await apiClient.get('/waitlist/my');
  return response.data;
};

export const cancelWaitlistApi = async (id) => {
  const response = await apiClient.patch(`/waitlist/${id}/cancel`);
  return response.data;
};

export const acceptWaitlistOfferApi = async (id) => {
  const response = await apiClient.post(`/waitlist/${id}/accept`);
  return response.data;
};

export const rejectWaitlistOfferApi = async (id) => {
  const response = await apiClient.post(`/waitlist/${id}/reject`);
  return response.data;
};
