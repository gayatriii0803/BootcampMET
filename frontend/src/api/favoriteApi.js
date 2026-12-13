import apiClient from './apiClient';

export const getMyFavoritesApi = async () => {
  const response = await apiClient.get('/favorites/my');
  return response.data;
};

export const addFavoriteApi = async (providerId) => {
  const response = await apiClient.post(`/favorites/${providerId}`);
  return response.data;
};

export const removeFavoriteApi = async (providerId) => {
  const response = await apiClient.delete(`/favorites/${providerId}`);
  return response.data;
};
