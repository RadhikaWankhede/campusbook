/* CampusBook UI.
   Vanilla JS, no build step. Views are functions that return HTML strings. */

const state = { me: null, route: null };

const $  = (sel) => document.querySelector(sel);
const el = (id) => document.getElementById(id);

/* ---- helpers ----------------------------------------------------------- */

const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) =>
  ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

const MONTHS = ['JAN', 'FEB', 'MAR', 'APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC'];

const hhmm = (t) => (t || '').slice(0, 5);

function toast(message, kind) {
  const node = document.createElement('div');
  node.className = 'toast' + (kind === 'err' ? ' err' : '');
  node.textContent = message;
  el('toast').appendChild(node);
  setTimeout(() => node.remove(), 4200);
}

function relative(iso) {
  const mins = Math.round((Date.now() - new Date(iso)) / 60000);
  if (mins < 1) return 'just now';
  if (mins < 60) return mins + 'm ago';
  if (mins < 1440) return Math.round(mins / 60) + 'h ago';
  return Math.round(mins / 1440) + 'd ago';
}

function empty(title, line) {
  return `<div class="empty"><strong>${esc(title)}</strong>${esc(line)}</div>`;
}

/* The signature element: the two status fields, drawn as two gates. */
function gateMeter(b) {
  const cell = (label, status) =>
    `<span class="gate-cell ${status.toLowerCase()}">${label}</span>`;
  return `<span class="gate-meter" title="Mentor: ${b.mentorStatus} · Admin: ${b.adminStatus}">
    ${cell('MENTOR', b.mentorStatus)}${cell('ADMIN', b.adminStatus)}
  </span>`;
}

function bookingCard(b, extra = '') {
  const d = new Date(b.bookingDate + 'T00:00:00');
  const remarks = [
    b.mentorRemark ? `<div class="remark"><b>${esc(b.mentorName || 'Mentor')}:</b> ${esc(b.mentorRemark)}</div>` : '',
    b.adminRemark ? `<div class="remark"><b>${esc(b.adminName || 'Admin')}:</b> ${esc(b.adminRemark)}</div>` : ''
  ].join('');

  return `<article class="card booking">
    <div class="stamp">
      <div class="d">${d.getDate()}</div>
      <div class="m">${MONTHS[d.getMonth()]}</div>
      <div class="t">${hhmm(b.startTime)}<br>${hhmm(b.endTime)}</div>
    </div>
    <div class="booking-body">
      <h3>${esc(b.purpose)}</h3>
      <div class="booking-meta">
        <span class="mono">${esc(b.roomCode)}</span> · ${esc(b.roomName)} ·
        ${b.expectedAttendees} attending
      </div>
      <div class="booking-meta">Requested by ${esc(b.studentName)}</div>
      ${remarks}
    </div>
    <div class="booking-side">
      ${gateMeter(b)}
      ${extra}
    </div>
  </article>`;
}

/* ---- routing ----------------------------------------------------------- */

const ROUTES = {
  STUDENT: [
    { id: 'new',      label: 'Book a room',   title: 'Book a room',       sub: 'Pick a room and a window. We check it against confirmed bookings and the class timetable before it goes to your mentor.' },
    { id: 'mine',     label: 'My requests',   title: 'My requests',       sub: 'A request is yours only once both gates are green.' },
    { id: 'rooms',    label: 'Rooms',         title: 'Rooms',             sub: 'Everything bookable on campus, and what each room is timetabled for.' },
    { id: 'inbox',    label: 'Notifications', title: 'Notifications',     sub: 'Updates from your mentor and the admin office.' }
  ],
  MENTOR: [
    { id: 'queue',    label: 'To review',     title: 'Waiting on you',    sub: 'Gate one. Approve and it moves to the admin office; decline and it stops here.' },
    { id: 'history',  label: 'Reviewed',      title: 'Everything you have seen', sub: 'Requests from the students you mentor.' },
    { id: 'rooms',    label: 'Rooms',         title: 'Rooms',             sub: 'Everything bookable on campus.' },
    { id: 'inbox',    label: 'Notifications', title: 'Notifications',     sub: 'Updates on requests you have handled.' }
  ],
  ADMIN: [
    { id: 'overview', label: 'Overview',      title: 'Overview',          sub: 'Where every request currently sits.' },
    { id: 'confirm',  label: 'To confirm',    title: 'Ready to confirm',  sub: 'Gate two. A mentor has already approved these; the conflict check runs again on confirm.' },
    { id: 'all',      label: 'All requests',  title: 'All requests',      sub: 'Every request in the system.' },
    { id: 'rooms',    label: 'Rooms',         title: 'Rooms',             sub: 'Add rooms and retire the ones out of service.' },
    { id: 'inbox',    label: 'Notifications', title: 'Notifications',     sub: 'Requests that need an admin decision.' }
  ]
};

function renderNav() {
  const routes = ROUTES[state.me.role];
  el('nav').innerHTML = routes.map((r) => `
    <button data-route="${r.id}" aria-current="${state.route === r.id}">
      <span>${esc(r.label)}</span>
      ${r.id === 'inbox' ? '<span class="badge hidden" id="nav-badge">0</span>' : ''}
    </button>`).join('');

  el('nav').querySelectorAll('button').forEach((b) =>
    b.addEventListener('click', () => go(b.dataset.route)));
}

async function go(routeId) {
  state.route = routeId;
  const meta = ROUTES[state.me.role].find((r) => r.id === routeId);
  el('page-title').textContent = meta.title;
  el('page-sub').textContent = meta.sub;
  el('page-action').innerHTML = '';
  el('view').innerHTML = '<p class="muted">Loading…</p>';
  renderNav();

  try {
    await VIEWS[routeId]();
  } catch (e) {
    el('view').innerHTML = `<div class="note err">${esc(e.message)}</div>`;
  }
  refreshBadge();
}

/* ---- views ------------------------------------------------------------- */

const VIEWS = {

  /* Student: the booking form, with a live availability probe. */
  async new() {
    const rooms = await API.rooms();
    const today = new Date().toISOString().slice(0, 10);

    el('view').innerHTML = `
      <div class="card" style="max-width:560px">
        <div id="book-note"></div>
        <form id="form-book">
          <div class="field">
            <label for="bk-room">Room</label>
            <select id="bk-room">
              ${rooms.map((r) => `<option value="${r.id}">${esc(r.code)} — ${esc(r.name)} (seats ${r.capacity})</option>`).join('')}
            </select>
          </div>
          <div class="field">
            <label for="bk-date">Date</label>
            <input id="bk-date" type="date" min="${today}" value="${today}" required>
          </div>
          <div class="field-row">
            <div class="field">
              <label for="bk-start">Starts</label>
              <input id="bk-start" type="time" value="17:00" step="900" required>
            </div>
            <div class="field">
              <label for="bk-end">Ends</label>
              <input id="bk-end" type="time" value="18:00" step="900" required>
            </div>
          </div>
          <div class="field-row">
            <div class="field">
              <label for="bk-purpose">Purpose</label>
              <input id="bk-purpose" maxlength="120" placeholder="Project review" required>
            </div>
            <div class="field">
              <label for="bk-attendees">People</label>
              <input id="bk-attendees" type="number" min="1" value="4" required>
            </div>
          </div>
          <div class="actions">
            <button type="button" class="btn ghost" id="btn-check">Check availability</button>
            <button type="submit" class="btn">Send to mentor</button>
          </div>
        </form>
      </div>`;

    const note = el('book-note');
    const read = () => ({
      roomId: +el('bk-room').value,
      bookingDate: el('bk-date').value,
      startTime: el('bk-start').value,
      endTime: el('bk-end').value,
      purpose: el('bk-purpose').value,
      expectedAttendees: +el('bk-attendees').value
    });

    el('btn-check').addEventListener('click', async () => {
      const f = read();
      try {
        const r = await API.availability(f.roomId, f.bookingDate, f.startTime, f.endTime);
        note.innerHTML = r.available
          ? `<div class="note ok">That window is free.</div>`
          : `<div class="note warn">Not free:<ul>${r.conflicts.map((c) => `<li>${esc(c)}</li>`).join('')}</ul></div>`;
      } catch (e) {
        note.innerHTML = `<div class="note err">${esc(e.message)}</div>`;
      }
    });

    el('form-book').addEventListener('submit', async (ev) => {
      ev.preventDefault();
      try {
        await API.createBooking(read());
        toast('Sent to your mentor');
        go('mine');
      } catch (e) {
        note.innerHTML = `<div class="note err">${esc(e.message)}</div>`;
      }
    });
  },

  /* Student: own requests, newest date first. */
  async mine() {
    const list = await API.myBookings();
    if (!list.length) {
      el('view').innerHTML = empty('Nothing booked yet', 'Head to "Book a room" to send your first request.');
      return;
    }
    el('view').innerHTML = `<div class="grid">${list.map((b) => {
      const canCancel = b.status === 'AWAITING_MENTOR' || b.status === 'AWAITING_ADMIN' || b.status === 'CONFIRMED';
      return bookingCard(b, canCancel
        ? `<button class="btn ghost small" data-cancel="${b.id}">Withdraw</button>` : '');
    }).join('')}</div>`;

    el('view').querySelectorAll('[data-cancel]').forEach((btn) =>
      btn.addEventListener('click', async () => {
        try {
          await API.cancelBooking(btn.dataset.cancel);
          toast('Request withdrawn');
          go('mine');
        } catch (e) { toast(e.message, 'err'); }
      }));
  },

  /* Mentor: gate one. */
  async queue() {
    const list = await API.mentorQueue();
    if (!list.length) {
      el('view').innerHTML = empty('Queue is clear', 'Nothing is waiting on your review.');
      return;
    }
    el('view').innerHTML = `<div class="grid">${list.map((b) => bookingCard(b, `
      <div class="actions">
        <button class="btn approve small" data-decide="${b.id}" data-approve="1">Approve</button>
        <button class="btn decline small" data-decide="${b.id}" data-approve="0">Decline</button>
      </div>`)).join('')}</div>`;
    wireDecisions(API.mentorDecision, 'queue');
  },

  async history() {
    const list = await API.mentorHistory();
    el('view').innerHTML = list.length
      ? `<div class="grid">${list.map((b) => bookingCard(b)).join('')}</div>`
      : empty('Nothing here yet', 'Requests from your students will show up here.');
  },

  /* Admin: gate two. */
  async confirm() {
    const list = await API.adminQueue();
    if (!list.length) {
      el('view').innerHTML = empty('Queue is clear', 'No mentor-approved requests are waiting.');
      return;
    }
    el('view').innerHTML = `<div class="grid">${list.map((b) => bookingCard(b, `
      <div class="actions">
        <button class="btn approve small" data-decide="${b.id}" data-approve="1">Confirm</button>
        <button class="btn decline small" data-decide="${b.id}" data-approve="0">Decline</button>
      </div>`)).join('')}</div>`;
    wireDecisions(API.adminDecision, 'confirm');
  },

  async overview() {
    const [stats, queue] = await Promise.all([API.stats(), API.adminQueue()]);
    const tile = (n, l) => `<div class="card stat"><div class="n">${n}</div><div class="l">${l}</div></div>`;
    el('view').innerHTML = `
      <div class="grid four" style="margin-bottom:26px">
        ${tile(stats.total, 'Total requests')}
        ${tile(stats.awaitingMentor, 'With mentors')}
        ${tile(stats.awaitingAdmin, 'With you')}
        ${tile(stats.confirmed, 'Confirmed')}
      </div>
      <h2 style="margin-bottom:12px">Waiting on you</h2>
      ${queue.length
        ? `<div class="grid">${queue.slice(0, 3).map((b) => bookingCard(b)).join('')}</div>`
        : empty('Queue is clear', 'Nothing needs an admin decision right now.')}`;
  },

  async all() {
    const list = await API.allBookings();
    el('view').innerHTML = list.length
      ? `<div class="grid">${list.map((b) => bookingCard(b)).join('')}</div>`
      : empty('No requests yet', 'Nothing has been submitted.');
  },

  /* Everyone: rooms, with the timetable that conflict layer 2 reads. */
  async rooms() {
    const rooms = await API.rooms();

    if (state.me.role === 'ADMIN') {
      el('page-action').innerHTML = '<button class="btn small" id="btn-add-room">Add a room</button>';
      el('btn-add-room').addEventListener('click', () => el('room-form').classList.toggle('hidden'));
    }

    el('view').innerHTML = `
      <div class="card hidden" id="room-form" style="max-width:560px;margin-bottom:18px">
        <div id="room-note"></div>
        <form id="form-room">
          <div class="field-row">
            <div class="field"><label for="rm-code">Code</label><input id="rm-code" placeholder="D-101" required></div>
            <div class="field"><label for="rm-name">Name</label><input id="rm-name" placeholder="Seminar Room" required></div>
          </div>
          <div class="field-row">
            <div class="field"><label for="rm-building">Building</label><input id="rm-building" required></div>
            <div class="field"><label for="rm-floor">Floor</label><input id="rm-floor" type="number" min="0" value="1" required></div>
          </div>
          <div class="field-row">
            <div class="field"><label for="rm-capacity">Seats</label><input id="rm-capacity" type="number" min="1" value="30" required></div>
            <div class="field"><label for="rm-facilities">Facilities</label><input id="rm-facilities" placeholder="Projector, AC"></div>
          </div>
          <button class="btn" type="submit">Add room</button>
        </form>
      </div>
      <div class="grid two">
        ${rooms.map((r) => `
          <article class="card room-card">
            <div>
              <div class="code">${esc(r.code)} · ${esc(r.building)} · Floor ${r.floor}</div>
              <h3>${esc(r.name)}</h3>
            </div>
            <div class="muted mono">${r.capacity} seats</div>
            <div class="facilities">${esc(r.facilities || 'No listed facilities')}</div>
            <div class="actions">
              <button class="btn ghost small" data-timetable="${r.id}">Timetable</button>
              ${state.me.role === 'ADMIN'
                ? `<button class="btn ghost small" data-retire="${r.id}">Retire</button>` : ''}
            </div>
            <div class="hidden" id="tt-${r.id}"></div>
          </article>`).join('')}
      </div>`;

    el('view').querySelectorAll('[data-timetable]').forEach((btn) =>
      btn.addEventListener('click', async () => {
        const box = el('tt-' + btn.dataset.timetable);
        box.classList.toggle('hidden');
        if (box.classList.contains('hidden') || box.dataset.loaded) return;
        const slots = await API.roomTimetable(btn.dataset.timetable);
        box.dataset.loaded = '1';
        box.innerHTML = slots.length
          ? `<div class="remark">${slots.map((s) =>
              `<div class="mono">${s.dayOfWeek.slice(0, 3)} ${hhmm(s.startTime)}–${hhmm(s.endTime)}</div>
               <div>${esc(s.courseName)} · ${esc(s.faculty || '')}</div>`).join('')}</div>`
          : `<div class="remark">No recurring classes. Free all week.</div>`;
      }));

    el('view').querySelectorAll('[data-retire]').forEach((btn) =>
      btn.addEventListener('click', async () => {
        try {
          await API.deactivateRoom(btn.dataset.retire);
          toast('Room is out of service');
          go('rooms');
        } catch (e) { toast(e.message, 'err'); }
      }));

    const form = el('form-room');
    if (form) {
      form.addEventListener('submit', async (ev) => {
        ev.preventDefault();
        try {
          await API.createRoom({
            code: el('rm-code').value,
            name: el('rm-name').value,
            building: el('rm-building').value,
            floor: +el('rm-floor').value,
            capacity: +el('rm-capacity').value,
            facilities: el('rm-facilities').value
          });
          toast('Room added');
          go('rooms');
        } catch (e) {
          el('room-note').innerHTML = `<div class="note err">${esc(e.message)}</div>`;
        }
      });
    }
  },

  /* Everyone: inbox. */
  async inbox() {
    const list = await API.notifications();
    el('page-action').innerHTML = list.length
      ? `<button class="btn ghost small" id="btn-read-all">Mark all read</button>` : '';

    el('view').innerHTML = list.length
      ? `<div class="grid">${list.map((n) => `
          <article class="card notif ${n.read ? '' : 'unread'}">
            <div class="notif-body">
              <h3>${esc(n.title)}</h3>
              <p>${esc(n.message)}</p>
            </div>
            <div class="notif-time">${relative(n.createdAt)}</div>
          </article>`).join('')}</div>`
      : empty('Inbox is empty', 'Updates land here as requests move through the workflow.');

    const btn = el('btn-read-all');
    if (btn) btn.addEventListener('click', async () => {
      await API.markAllRead();
      go('inbox');
    });
  }
};

function wireDecisions(decide, backTo) {
  el('view').querySelectorAll('[data-decide]').forEach((btn) =>
    btn.addEventListener('click', async () => {
      const approve = btn.dataset.approve === '1';
      const remark = prompt(approve ? 'Add a note (optional)' : 'Why are you declining?') || '';
      if (!approve && !remark.trim()) return;
      try {
        await decide(btn.dataset.decide, approve, remark);
        toast(approve ? 'Approved' : 'Declined');
        go(backTo);
      } catch (e) { toast(e.message, 'err'); }
    }));
}

/* ---- badge ------------------------------------------------------------- */

async function refreshBadge() {
  try {
    const { unread } = await API.unreadCount();
    const badge = el('nav-badge');
    if (!badge) return;
    badge.textContent = unread;
    badge.classList.toggle('hidden', unread === 0);
  } catch { /* not signed in */ }
}

/* ---- session ----------------------------------------------------------- */

async function enter(me) {
  state.me = me;
  el('me-name').textContent = me.fullName;
  el('me-dept').textContent = me.department || '';
  el('me-role').textContent = me.role;
  el('gate').classList.add('hidden');
  el('app').classList.remove('hidden');
  go(ROUTES[me.role][0].id);
}

function leave() {
  API.token.clear();
  state.me = null;
  el('app').classList.add('hidden');
  el('gate').classList.remove('hidden');
}

/* ---- sign-in screen ---------------------------------------------------- */

function showTab(which) {
  el('tab-login').setAttribute('aria-selected', which === 'login');
  el('tab-register').setAttribute('aria-selected', which === 'register');
  el('form-login').classList.toggle('hidden', which !== 'login');
  el('form-register').classList.toggle('hidden', which !== 'register');
  el('gate-note').innerHTML = '';
  if (which === 'register') loadMentorOptions();
}

async function loadMentorOptions() {
  try {
    const mentors = await API.mentors();
    el('rg-mentor').innerHTML = mentors
      .map((m) => `<option value="${m.id}">${esc(m.fullName)}${m.department ? ' — ' + esc(m.department) : ''}</option>`)
      .join('');
  } catch { /* nothing to offer */ }
}

el('tab-login').addEventListener('click', () => showTab('login'));
el('tab-register').addEventListener('click', () => showTab('register'));

el('rg-role').addEventListener('change', (e) =>
  el('rg-mentor-field').classList.toggle('hidden', e.target.value !== 'STUDENT'));

document.querySelectorAll('[data-fill]').forEach((btn) =>
  btn.addEventListener('click', () => {
    const [u, p] = btn.dataset.fill.split('|');
    showTab('login');
    el('li-username').value = u;
    el('li-password').value = p;
  }));

el('form-login').addEventListener('submit', async (ev) => {
  ev.preventDefault();
  try {
    const res = await API.login(el('li-username').value, el('li-password').value);
    API.token.set(res.token);
    enter(res.user);
  } catch (e) {
    el('gate-note').innerHTML = `<div class="note err">${esc(e.message)}</div>`;
  }
});

el('form-register').addEventListener('submit', async (ev) => {
  ev.preventDefault();
  const role = el('rg-role').value;
  try {
    const res = await API.register({
      username: el('rg-username').value,
      password: el('rg-password').value,
      fullName: el('rg-fullname').value,
      email: el('rg-email').value,
      role,
      department: el('rg-department').value,
      mentorId: role === 'STUDENT' ? +el('rg-mentor').value : null
    });
    API.token.set(res.token);
    enter(res.user);
  } catch (e) {
    el('gate-note').innerHTML = `<div class="note err">${esc(e.message)}</div>`;
  }
});

el('btn-logout').addEventListener('click', leave);

/* ---- boot -------------------------------------------------------------- */

(async function boot() {
  if (!API.token.get()) return;
  try {
    enter(await API.me());
  } catch {
    API.token.clear();
  }
})();
