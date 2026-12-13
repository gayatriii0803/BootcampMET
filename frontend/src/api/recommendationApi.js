import apiClient from './apiClient';

export const getRecommendationsApi = async ({
  preferredDate,
  preferredTime,
  department,
  providerId,
  branchId,
  limit = 6,
} = {}) => {
  const params = { limit };
  if (preferredDate) params.preferredDate = preferredDate;
  if (preferredTime) params.preferredTime = preferredTime;
  if (department) params.department = department;
  if (providerId) params.providerId = providerId;
  if (branchId) params.branchId = branchId;
  const response = await apiClient.get('/recommendations', { params });
  return response.data;
};
