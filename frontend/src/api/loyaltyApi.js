import apiClient from './apiClient';

export const getMyLoyaltyApi = async () => {
  const response = await apiClient.get('/loyalty/my');
  return response.data;
};

export const redeemLoyaltyApi = async () => {
  const response = await apiClient.post('/loyalty/redeem');
  return response.data;
};

export const getAdminLoyaltyApi = async () => {
  const response = await apiClient.get('/loyalty/admin');
  return response.data;
};

export const updateLoyaltyRulesApi = async (payload) => {
  const response = await apiClient.put('/loyalty/admin/rules', payload);
  return response.data;
};

export const adjustAdminLoyaltyApi = async (userId, pointsDelta, reason) => {
  const response = await apiClient.post('/loyalty/admin/adjust', {
    userId,
    pointsDelta,
    reason,
  });
  return response.data;
};
