import apiClient from './apiClient';

export const submitReviewApi = async (payload) => {
  const response = await apiClient.post('/reviews', payload);
  return response.data;
};

export const getProviderReviewsApi = async (providerId) => {
  const response = await apiClient.get(`/reviews/provider/${providerId}`);
  return response.data;
};
