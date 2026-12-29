const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '');

const getAuthToken = () => localStorage.getItem('authToken');

const setAuthToken = (token) => {
  localStorage.setItem('authToken', token);
};

const removeAuthToken = () => {
  localStorage.removeItem('authToken');
};

const parseErrorMessage = async (response) => {
  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    const data = await response.json().catch(() => null);
    if (data?.fieldErrors) {
      const firstFieldMsg = Object.values(data.fieldErrors)[0];
      if (firstFieldMsg) return firstFieldMsg;
    }
    if (data?.message) return data.message;
    if (data?.error) return data.error;
  }
  const text = await response.text().catch(() => '');
  return text || `Request failed (${response.status})`;
};

const apiRequest = async (url, options = {}) => {
  const token = getAuthToken();

  const config = {
    method: options.method || 'GET',
    headers: {
      'Content-Type': 'application/json',
      ...(token && { Authorization: `Bearer ${token}` }),
      ...options.headers,
    },
    ...(options.body !== undefined && { body: JSON.stringify(options.body) }),
  };

  const response = await fetch(`${API_BASE_URL}${url}`, config);

  if (!response.ok) {
    const message = await parseErrorMessage(response);
    const error = new Error(message);
    error.status = response.status;
    throw error;
  }

  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    return response.json();
  }
  return response.text();
};

export const authAPI = {
  login: async (credentials) => {
    const response = await apiRequest('/auth/login', {
      method: 'POST',
      body: credentials,
    });
    if (response.token) {
      setAuthToken(response.token);
    }
    return response;
  },

  signup: async (userData) => {
    const response = await apiRequest('/auth/signup', {
      method: 'POST',
      body: userData,
    });
    if (response.token) {
      setAuthToken(response.token);
    }
    return response;
  },

  logout: () => {
    removeAuthToken();
  },

  getCurrentUser: async () => apiRequest('/auth/me'),
};

export const messagesAPI = {
  sendMessage: async (messageData) =>
    apiRequest('/messages/send', {
      method: 'POST',
      body: messageData,
    }),

  getConversation: async (userEmail) =>
    apiRequest(`/messages/conversation/${encodeURIComponent(userEmail)}`),

  getAllConversations: async () => apiRequest('/messages/conversations'),

  markAsRead: async (messageId) =>
    apiRequest(`/messages/${encodeURIComponent(messageId)}/read`, {
      method: 'PUT',
    }),

  getUnreadMessages: async () => apiRequest('/messages/unread'),
};

export const usersAPI = {
  getAllUsers: async () => apiRequest('/users'),

  getUserById: async (userId) => apiRequest(`/users/${encodeURIComponent(userId)}`),

  updateUser: async (userData) =>
    apiRequest('/users/profile', {
      method: 'PUT',
      body: userData,
    }),

  followUser: async (userEmail) =>
    apiRequest(`/users/follow/${encodeURIComponent(userEmail)}`, {
      method: 'POST',
    }),

  unfollowUser: async (userEmail) =>
    apiRequest(`/users/follow/${encodeURIComponent(userEmail)}`, {
      method: 'DELETE',
    }),

  searchUsers: async (query) =>
    apiRequest(`/users/search?query=${encodeURIComponent(query)}`),

  getUserByEmail: async (email) =>
    apiRequest(`/users/email/${encodeURIComponent(email)}`),
};

export { API_BASE_URL, getAuthToken, setAuthToken, removeAuthToken };
