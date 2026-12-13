import apiClient from './apiClient';

export const sendChatbotMessageApi = async (message, inputMode = 'TEXT') => {
  const response = await apiClient.post('/chatbot/message', { message, inputMode });
  return response.data;
};

export const sendVoiceCommandApi = async (message) => {
  const response = await apiClient.post('/chatbot/voice', { message, inputMode: 'VOICE' });
  return response.data;
};

export const confirmChatbotActionApi = async (payload) => {
  const response = await apiClient.post('/chatbot/confirm', payload);
  return response.data;
};
