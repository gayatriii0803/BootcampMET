import apiClient from './apiClient';

export const getProviderCrowdInsightsApi = async (params = {}) => {
  const response = await apiClient.get('/intelligence/crowd/providers', { params });
  return response.data;
};

export const getCrowdOverviewApi = async (date) => {
  const response = await apiClient.get('/intelligence/crowd/overview', {
    params: date ? { date } : {},
  });
  return response.data;
};

export const getWorkloadRecommendationsApi = async (date) => {
  const response = await apiClient.get('/intelligence/workload', {
    params: date ? { date } : {},
  });
  return response.data;
};

export const getDigitalQueueTwinApi = async (params = {}) => {
  const response = await apiClient.get('/intelligence/digital-twin', { params });
  return response.data;
};

export const getIotDisplayFeedApi = async (params = {}) => {
  const response = await apiClient.get('/intelligence/iot-display', { params });
  return response.data;
};

export const estimateArrivalApi = async (payload) => {
  const response = await apiClient.post('/intelligence/arrival-estimate', payload);
  return response.data;
};

export const getFeedbackIntelligenceApi = async (providerId) => {
  const response = await apiClient.get('/intelligence/feedback', {
    params: providerId ? { providerId } : {},
  });
  return response.data;
};

export const triggerReminderRunApi = async () => {
  const response = await apiClient.post('/intelligence/automation/run-reminders');
  return response.data;
};
