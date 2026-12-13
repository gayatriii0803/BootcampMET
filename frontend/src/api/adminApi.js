import apiClient from './apiClient';

export const getAdminStatsApi = async () => {
  const response = await apiClient.get('/admin/stats');
  return response.data;
};

export const getAdminUsersApi = async () => {
  const response = await apiClient.get('/admin/users');
  return response.data;
};

export const toggleAdminUserStatusApi = async (userId, isActive) => {
  const response = await apiClient.patch(`/admin/users/${userId}/status`, { isActive });
  return response.data;
};

export const getAdminProvidersApi = async () => {
  const response = await apiClient.get('/admin/providers');
  return response.data;
};

export const toggleAdminProviderAvailabilityApi = async (providerId, isAvailable) => {
  const response = await apiClient.patch(`/admin/providers/${providerId}/availability`, {
    isAvailable,
  });
  return response.data;
};

export const getAdminAppointmentsApi = async () => {
  const response = await apiClient.get('/admin/appointments');
  return response.data;
};

export const getAdminQueuesApi = async (date) => {
  const params = date ? { date } : {};
  const response = await apiClient.get('/admin/queues', { params });
  return response.data;
};

export const getAdminWeeklyAnalyticsApi = async () => {
  const response = await apiClient.get('/admin/analytics/weekly');
  return response.data;
};

export const getAdminLeaderboardApi = async () => {
  const response = await apiClient.get('/admin/leaderboard');
  return response.data;
};

export const broadcastNotificationApi = async (payload) => {
  const response = await apiClient.post('/admin/broadcast', payload);
  return response.data;
};

export const getAdminQueueDashboardApi = async (date) => {
  const params = date ? { date } : {};
  const response = await apiClient.get('/admin/queue-dashboard', { params });
  return response.data;
};

export const getAdvancedAnalyticsApi = async ({ startDate, endDate, providerId } = {}) => {
  const params = {};
  if (startDate) params.startDate = startDate;
  if (endDate) params.endDate = endDate;
  if (providerId) params.providerId = providerId;
  const response = await apiClient.get('/admin/analytics/advanced', { params });
  return response.data;
};

export const getAuditLogsApi = async ({ startDate, endDate, userId, actionType, q } = {}) => {
  const params = {};
  if (startDate) params.startDate = startDate;
  if (endDate) params.endDate = endDate;
  if (userId) params.userId = userId;
  if (actionType) params.actionType = actionType;
  if (q) params.q = q;
  const response = await apiClient.get('/admin/audit-logs', { params });
  return response.data;
};

export const getAdminWaitlistApi = async (status) => {
  const params = status ? { status } : {};
  const response = await apiClient.get('/admin/waitlist', { params });
  return response.data;
};

export const cancelAdminWaitlistApi = async (id) => {
  const response = await apiClient.delete(`/admin/waitlist/${id}`);
  return response.data;
};

export const getAdminPriorityQueueApi = async (date) => {
  const params = date ? { date } : {};
  const response = await apiClient.get('/admin/priority-queue', { params });
  return response.data;
};

export const getAdminNoShowAnalyticsApi = async () => {
  const response = await apiClient.get('/admin/no-show-analytics');
  return response.data;
};

export const updateAdminNoShowPolicyApi = async (payload) => {
  const response = await apiClient.put('/admin/no-show-policy', payload);
  return response.data;
};

export const updateAdminUserRestrictionApi = async (userId, restricted, reason) => {
  const response = await apiClient.patch(`/admin/users/${userId}/restriction`, {
    restricted,
    reason,
  });
  return response.data;
};

export const getAdminReviewsApi = async () => {
  const response = await apiClient.get('/admin/reviews');
  return response.data;
};

export const moderateAdminReviewApi = async (id, visible, moderationNote) => {
  const response = await apiClient.patch(`/admin/reviews/${id}/moderate`, {
    visible,
    moderationNote,
  });
  return response.data;
};

export const deleteAdminReviewApi = async (id) => {
  const response = await apiClient.delete(`/admin/reviews/${id}`);
  return response.data;
};

export const getEmailStatusApi = async () => {
  const response = await apiClient.get('/admin/email-status');
  return response.data;
};

export const sendTestEmailApi = async (email) => {
  const response = await apiClient.post('/admin/test-email', { email });
  return response.data;
};
