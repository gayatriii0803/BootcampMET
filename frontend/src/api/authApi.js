import apiClient from './apiClient';

export const registerApi = async (payload) => {
  const response = await apiClient.post('/auth/register', payload);
  return response.data;
};

export const loginApi = async (payload) => {
  const response = await apiClient.post('/auth/login', payload);
  return response.data;
};

export const getMeApi = async () => {
  const response = await apiClient.get('/auth/me');
  return response.data;
};

export const updateProfileApi = async (payload) => {
  const response = await apiClient.put('/auth/profile', payload);
  return response.data;
};

export const changePasswordApi = async (payload) => {
  const response = await apiClient.patch('/auth/change-password', payload);
  return response.data;
};

export const forgotPasswordApi = async (email) => {
  const response = await apiClient.post('/auth/forgot-password', { email });
  return response.data;
};

export const resetPasswordApi = async (payload) => {
  const response = await apiClient.post('/auth/reset-password', payload);
  return response.data;
};
