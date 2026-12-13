import apiClient from './apiClient';

export const getActiveCouponsApi = async () => {
  const response = await apiClient.get('/coupons/active');
  return response.data;
};

export const validateCouponApi = async (code, amount) => {
  const params = { code };
  if (amount !== undefined && amount !== null) params.amount = amount;
  const response = await apiClient.get('/coupons/validate', { params });
  return response.data;
};

export const getAdminCouponsApi = async () => {
  const response = await apiClient.get('/coupons/admin');
  return response.data;
};

export const createAdminCouponApi = async (payload) => {
  const response = await apiClient.post('/coupons/admin', payload);
  return response.data;
};

export const toggleAdminCouponStatusApi = async (couponId, isActive) => {
  const response = await apiClient.patch(`/coupons/admin/${couponId}/status`, { isActive });
  return response.data;
};
