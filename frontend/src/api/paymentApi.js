import apiClient from './apiClient';

export const createPaymentOrderApi = async (appointmentId) => {
  const response = await apiClient.post('/payments/orders', { appointmentId });
  return response.data;
};

export const verifyPaymentApi = async (payload) => {
  const response = await apiClient.post('/payments/verify', payload);
  return response.data;
};

export const recordPaymentFailureApi = async (razorpayOrderId, reason) => {
  const response = await apiClient.post('/payments/fail', { razorpayOrderId, reason });
  return response.data;
};

export const getMyPaymentsApi = async () => {
  const response = await apiClient.get('/payments/my');
  return response.data;
};

export const getAdminPaymentsApi = async () => {
  const response = await apiClient.get('/payments/admin');
  return response.data;
};

export const refundPaymentApi = async (transactionId, reason) => {
  const response = await apiClient.post(`/payments/${transactionId}/refund`, { reason });
  return response.data;
};
