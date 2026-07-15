/* CampusBook API client.
   One place that knows about the token, so nothing else has to. */

const API = (() => {
  const KEY = 'campusbook.token';

  const token = {
    get: () => localStorage.getItem(KEY),
    set: (t) => localStorage.setItem(KEY, t),
    clear: () => localStorage.removeItem(KEY)
  };

  async function request(method, path, body) {
    const headers = { 'Content-Type': 'application/json' };
    const t = token.get();
    if (t) headers['Authorization'] = 'Bearer ' + t;

    const res = await fetch('/api' + path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body)
    });

    if (res.status === 204) return null;

    let payload = null;
    try { payload = await res.json(); } catch { /* empty body */ }

    if (!res.ok) {
      const err = new Error((payload && payload.message) || 'Something went wrong (' + res.status + ')');
      err.status = res.status;
      throw err;
    }
    return payload;
  }

  const qs = (params) =>
    '?' + Object.entries(params)
      .filter(([, v]) => v !== undefined && v !== null && v !== '')
      .map(([k, v]) => encodeURIComponent(k) + '=' + encodeURIComponent(v))
      .join('&');

  return {
    token,

    // auth
    login: (username, password) => request('POST', '/auth/login', { username, password }),
    register: (payload) => request('POST', '/auth/register', payload),
    me: () => request('GET', '/auth/me'),
    mentors: () => request('GET', '/auth/mentors'),
    users: () => request('GET', '/auth/users'),

    // rooms
    rooms: () => request('GET', '/rooms'),
    room: (id) => request('GET', '/rooms/' + id),
    roomTimetable: (id) => request('GET', '/rooms/' + id + '/timetable'),
    createRoom: (payload) => request('POST', '/rooms', payload),
    deactivateRoom: (id) => request('DELETE', '/rooms/' + id),

    // bookings
    createBooking: (payload) => request('POST', '/bookings', payload),
    myBookings: () => request('GET', '/bookings/mine'),
    allBookings: () => request('GET', '/bookings'),
    cancelBooking: (id) => request('POST', '/bookings/' + id + '/cancel'),
    mentorQueue: () => request('GET', '/bookings/pending/mentor'),
    mentorHistory: () => request('GET', '/bookings/mentor/history'),
    mentorDecision: (id, approve, remark) =>
      request('PUT', '/bookings/' + id + '/mentor-decision', { approve, remark }),
    adminQueue: () => request('GET', '/bookings/pending/admin'),
    adminDecision: (id, approve, remark) =>
      request('PUT', '/bookings/' + id + '/admin-decision', { approve, remark }),
    stats: () => request('GET', '/bookings/stats'),
    availability: (roomId, date, startTime, endTime) =>
      request('GET', '/bookings/availability' + qs({ roomId, date, startTime, endTime })),

    // notifications
    notifications: () => request('GET', '/notifications'),
    unreadCount: () => request('GET', '/notifications/count'),
    markRead: (id) => request('PUT', '/notifications/' + id + '/read'),
    markAllRead: () => request('PUT', '/notifications/read-all'),
    clearInbox: () => request('DELETE', '/notifications')
  };
})();
