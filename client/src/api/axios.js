import axios from 'axios';

/**
 * The session token lives in an HttpOnly cookie set by the server: this code never sees it,
 * so an injected script cannot steal it. The X-Requested-With header is the anti-CSRF marker
 * the server requires on every state-changing request.
 */
const api = axios.create({
  baseURL: '/api',
  withCredentials: true,
  timeout: 15000,
  headers: { 'Content-Type': 'application/json', 'X-Requested-With': 'XMLHttpRequest' },
});

let onUnauthorized = () => {};
export const setUnauthorizedHandler = (fn) => { onUnauthorized = fn; };

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const url = error.config?.url || '';
    if (error.response?.status === 401 && !url.startsWith('/auth/')) {
      onUnauthorized();
    }
    return Promise.reject(error);
  }
);

/** Turns any API error into one readable sentence. */
export function errorMessage(err, fallback = 'Something went wrong. Please try again.') {
  if (!err?.response) return 'Cannot reach the server. Check your connection and try again.';
  return err.response.data?.message || fallback;
}

export const authApi = {
  register: (data) => api.post('/auth/register', data),
  login: (data) => api.post('/auth/login', data),
  logout: () => api.post('/auth/logout'),
  me: () => api.get('/auth/me'),
};

export const doctorApi = {
  search: (params) => api.get('/doctors', { params }),
  getById: (id) => api.get(`/doctors/${id}`),
  getSlots: (id, date) => api.get(`/doctors/${id}/slots`, { params: { date } }),
  getMyProfile: () => api.get('/doctors/me/profile'),
  saveMyProfile: (data) => api.put('/doctors/me/profile', data),
  getMyAvailability: () => api.get('/doctors/me/availability'),
  setMyAvailability: (windows) => api.put('/doctors/me/availability', windows),
};

export const appointmentApi = {
  book: (data) => api.post('/appointments', data),
  getMine: () => api.get('/appointments/my'),
  getDoctorSchedule: (date) => api.get('/appointments/doctor', { params: { date } }),
  updateStatus: (id, data) => api.put(`/appointments/${id}/status`, data),
};

export const assistantApi = {
  status: () => api.get('/assistant/status'),
  /** messages: [{ role: 'user' | 'assistant', content }] — the whole conversation, server keeps nothing */
  booking: (messages) => api.post('/assistant/booking', { messages }, { timeout: 30000 }),
};

export default api;
