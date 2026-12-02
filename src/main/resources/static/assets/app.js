const state = {
    token: localStorage.getItem('tickethub_token') || '',
    user: JSON.parse(localStorage.getItem('tickethub_user') || 'null')
};

const $ = (sel) => document.querySelector(sel);

function showAlert(msg) {
    const box = $('#alertBox');
    box.textContent = msg;
    box.classList.remove('hidden');
}

function clearAlert() {
    $('#alertBox').classList.add('hidden');
    $('#alertBox').textContent = '';
}

function logout(reason = '') {
    state.token = '';
    state.user = null;
    localStorage.removeItem('tickethub_token');
    localStorage.removeItem('tickethub_user');
    $('#appSection').classList.add('hidden');
    $('#userBar').classList.add('hidden');
    $('#authSection').classList.remove('hidden');
    if (reason) showAlert(reason);
}

async function api(path, { method = 'GET', body, token = state.token } = {}) {
    const headers = {
        'Content-Type': 'application/json',
        'ngrok-skip-browser-warning': 'true'
    };
    if (token) headers.Authorization = 'Bearer ' + token;

    const res = await fetch(path, {
        method,
        headers,
        body: body !== undefined ? JSON.stringify(body) : undefined
    });

    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch (_) { /* non-JSON */ }

    if (!res.ok) {
        if (res.status === 401 && token === state.token && state.token && !path.startsWith('/api/auth/')) {
            logout('Session expired or token rejected - please log in again.');
        }
        const err = new Error((data && (data.message || data.error)) || ('HTTP ' + res.status));
        err.status = res.status;
        throw err;
    }
    return data;
}

function parseJwt(token) {
    try {
        const [, payload] = token.split('.');
        const json = atob(payload.replace(/-/g, '+').replace(/_/g, '/'));
        return JSON.parse(json);
    } catch {
        return null;
    }
}

function setSession(authResponse) {
    const token = authResponse.token || authResponse.accessToken || '';
    const payload = parseJwt(token) || {};
    const user = {
        username: authResponse.username || payload.sub || '',
        role: (authResponse.role || payload.role || '').replace(/^ROLE_/, '')
    };
    state.token = token;
    state.user = user;
    localStorage.setItem('tickethub_token', token);
    localStorage.setItem('tickethub_user', JSON.stringify(user));
    renderSession();
}

function renderSession() {
    if (!state.token || !state.user) return logout();
    clearAlert();
    $('#authSection').classList.add('hidden');
    $('#appSection').classList.remove('hidden');
    $('#userBar').classList.remove('hidden');
    $('#userBadge').textContent = `${state.user.username} · ${state.user.role}`;

    const isAdmin = state.user.role === 'ADMIN';
    const isStaff = isAdmin || state.user.role === 'ORGANIZER';
    document.querySelectorAll('.admin-only').forEach((el) => el.classList.toggle('hidden', !isAdmin));
    document.querySelectorAll('.staff-only').forEach((el) => el.classList.toggle('hidden', !isStaff));

    loadEvents();
    renderJwtInspector();
}

function switchView(viewId) {
    document.querySelectorAll('.view').forEach((v) => v.classList.add('hidden'));
    $('#' + viewId).classList.remove('hidden');
    document.querySelectorAll('.pill').forEach((p) => p.classList.toggle('active', p.dataset.view === viewId));

    if (viewId === 'eventsView') loadEvents($('#searchInput').value.trim());
    if (viewId === 'reservationsView') loadReservations();
    if (viewId === 'adminView') loadAdmin();
    if (viewId === 'jwtView') renderJwtInspector();
}

async function loadEvents(keyword = '') {
    try {
        const q = keyword ? `?search=${encodeURIComponent(keyword)}` : '';
        const events = await api(`/api/events${q}`);
        const grid = $('#eventsGrid');
        grid.innerHTML = '';

        (events || []).forEach((ev) => {
            const id = ev.id || ev._id;
            const eventTitle = ev.name || ev.title || '';
            const total = Number(ev.totalSeats || 0);
            const available = Number(ev.availableSeats ?? total);
            const booked = Math.max(0, total - available);
            const pct = total > 0 ? Math.min(100, Math.round((booked / total) * 100)) : 0;
            const unitPrice = Number(ev.ticketPrice ?? ev.price ?? 0);

            const card = document.createElement('div');
            card.className = 'card stack';
            card.innerHTML = `
        <div class="row between">
          <strong>${escapeHtml(eventTitle)}</strong>
          <span class="badge" style="color:inherit;background:var(--bg)">${available} available</span>
        </div>
        <div class="muted">${escapeHtml(ev.venue || '')}</div>
        <div class="muted">${escapeHtml(ev.eventDate || '')}</div>
        <p>${escapeHtml(ev.description || '')}</p>
        <div class="meter"><div style="width:${pct}%"></div></div>
        <div class="row between">
          <span class="muted">${booked}/${total} booked</span>
          <strong>Rs. ${unitPrice.toFixed(2)}</strong>
        </div>
      `;

            const actions = document.createElement('div');
            actions.className = 'row';

            if (state.user.role === 'CUSTOMER') {
                const seatInput = document.createElement('input');
                seatInput.type = 'number';
                seatInput.min = '1';
                seatInput.max = '10';
                seatInput.value = '2';
                seatInput.style.width = '75px';

                const bookBtn = document.createElement('button');
                bookBtn.type = 'button';
                bookBtn.className = 'btn btn-primary btn-sm';
                bookBtn.textContent = 'Book';
                bookBtn.onclick = async () => {
                    clearAlert();
                    try {
                        await api('/api/reservations', {
                            method: 'POST',
                            body: { eventId: id, seats: Number(seatInput.value) }
                        });
                        await loadEvents($('#searchInput').value.trim());
                    } catch (e) {
                        showAlert(e.message);
                    }
                };
                actions.append(seatInput, bookBtn);
            }

            if (state.user.role === 'ADMIN' || state.user.role === 'ORGANIZER') {
                const editBtn = document.createElement('button');
                editBtn.type = 'button';
                editBtn.className = 'btn btn-sm';
                editBtn.textContent = 'Edit';
                editBtn.onclick = () => openEventForm(ev);
                actions.appendChild(editBtn);
            }

            if (state.user.role === 'ADMIN') {
                const delBtn = document.createElement('button');
                delBtn.type = 'button';
                delBtn.className = 'btn btn-danger btn-sm';
                delBtn.textContent = 'Delete';
                delBtn.onclick = async () => {
                    clearAlert();
                    try {
                        await api(`/api/events/${id}`, { method: 'DELETE' });
                        await loadEvents($('#searchInput').value.trim());
                    } catch (e) {
                        showAlert(e.message);
                    }
                };
                actions.appendChild(delBtn);
            }

            card.appendChild(actions);
            grid.appendChild(card);
        });
    } catch (e) {
        showAlert(e.message);
    }
}

function openEventForm(ev = null) {
    const form = $('#eventForm');
    form.classList.remove('hidden');
    $('#eventFormTitle').textContent = ev ? 'Edit Event' : 'Create Event';
    form.elements.id.value = ev ? (ev.id || ev._id || '') : '';
    form.elements.title.value = ev ? (ev.name || ev.title || '') : '';
    form.elements.venue.value = ev ? (ev.venue || '') : '';
    form.elements.description.value = ev ? (ev.description || '') : '';
    form.elements.eventDate.value = ev && ev.eventDate ? String(ev.eventDate).slice(0, 16) : '';
    form.elements.totalSeats.value = ev ? (ev.totalSeats ?? 20) : 20;
    form.elements.price.value = ev ? (ev.ticketPrice ?? ev.price ?? 1000) : 1000;
}

async function loadReservations() {
    try {
        const path = state.user.role === 'CUSTOMER' ? '/api/reservations/my' : '/api/reservations';
        const items = await api(path);
        const list = $('#reservationsList');
        list.innerHTML = '';

        (items || []).forEach((r) => {
            const id = r.id || r._id;
            const card = document.createElement('div');
            card.className = 'card row between';

            const info = document.createElement('div');
            info.innerHTML = `
        <strong>${escapeHtml(r.eventName || r.eventTitle || r.eventId || '')}</strong>
        <div class="muted">User: ${escapeHtml(r.username || '')} · Status: ${escapeHtml(r.status || 'CONFIRMED')}</div>
      `;

            const controls = document.createElement('div');
            controls.className = 'row';

            if (state.user.role === 'CUSTOMER') {
                const seatsInput = document.createElement('input');
                seatsInput.type = 'number';
                seatsInput.min = '1';
                seatsInput.max = '10';
                seatsInput.value = r.seats ?? r.seatCount ?? 1;
                seatsInput.style.width = '75px';

                const updBtn = document.createElement('button');
                updBtn.type = 'button';
                updBtn.className = 'btn btn-sm';
                updBtn.textContent = 'Update Seats';
                updBtn.onclick = async () => {
                    clearAlert();
                    try {
                        await api(`/api/reservations/${id}`, {
                            method: 'PUT',
                            body: { seats: Number(seatsInput.value) }
                        });
                        await loadReservations();
                    } catch (e) {
                        showAlert(e.message);
                    }
                };
                controls.append(seatsInput, updBtn);
            } else {
                controls.innerHTML = `<span class="badge" style="color:inherit;background:var(--bg)">${r.seats ?? r.seatCount ?? 0} seats</span>`;
            }

            const cancelBtn = document.createElement('button');
            cancelBtn.type = 'button';
            cancelBtn.className = 'btn btn-danger btn-sm';
            cancelBtn.textContent = 'Cancel';
            cancelBtn.onclick = async () => {
                clearAlert();
                try {
                    await api(`/api/reservations/${id}`, { method: 'DELETE' });
                    await loadReservations();
                } catch (e) {
                    showAlert(e.message);
                }
            };
            controls.appendChild(cancelBtn);

            card.append(info, controls);
            list.appendChild(card);
        });
    } catch (e) {
        showAlert(e.message);
    }
}

async function loadAdmin() {
    try {
        const [stats, users] = await Promise.all([api('/api/admin/stats'), api('/api/admin/users')]);
        const statsGrid = $('#statsCards');
        statsGrid.innerHTML = Object.entries(stats || {})
            .map(([k, v]) => `<div class="card"><div class="muted">${escapeHtml(k)}</div><strong>${escapeHtml(String(v))}</strong></div>`)
            .join('');

        const usersList = $('#usersList');
        usersList.innerHTML = '';

        (users || []).forEach((u) => {
            const id = u.id || u._id;
            const row = document.createElement('div');
            row.className = 'card row between';

            const nameInput = document.createElement('input');
            nameInput.type = 'text';
            nameInput.value = u.fullName || u.name || '';
            nameInput.style.maxWidth = '200px';

            const meta = document.createElement('div');
            meta.innerHTML = `<strong>${escapeHtml(u.username)}</strong> <span class="muted">(${escapeHtml(u.role || '')})</span>`;

            const saveBtn = document.createElement('button');
            saveBtn.type = 'button';
            saveBtn.className = 'btn btn-sm';
            saveBtn.textContent = 'Save Name';
            saveBtn.onclick = async () => {
                clearAlert();
                try {
                    await api(`/api/admin/users/${id}`, {
                        method: 'PUT',
                        body: { fullName: nameInput.value }
                    });
                    await loadAdmin();
                } catch (e) {
                    showAlert(e.message);
                }
            };

            const delBtn = document.createElement('button');
            delBtn.type = 'button';
            delBtn.className = 'btn btn-danger btn-sm';
            delBtn.textContent = 'Delete';
            delBtn.onclick = async () => {
                clearAlert();
                try {
                    await api(`/api/admin/users/${id}`, { method: 'DELETE' });
                    await loadAdmin();
                } catch (e) {
                    showAlert(e.message);
                }
            };

            row.append(meta, nameInput, saveBtn, delBtn);
            usersList.appendChild(row);
        });
    } catch (e) {
        showAlert(e.message);
    }
}

function renderJwtInspector() {
    $('#jwtRaw').value = state.token;
    $('#jwtDecoded').textContent = JSON.stringify(parseJwt(state.token), null, 2);
}

function escapeHtml(str) {
    return String(str)
        .replace(/&/g, '&')
        .replace(/</g, '<')
        .replace(/>/g, '>')
        .replace(/"/g, '"');
}

// Event listeners
$('#tabLogin').onclick = () => {
    $('#tabLogin').classList.add('active');
    $('#tabRegister').classList.remove('active');
    $('#loginForm').classList.remove('hidden');
    $('#registerForm').classList.add('hidden');
};

$('#tabRegister').onclick = () => {
    $('#tabRegister').classList.add('active');
    $('#tabLogin').classList.remove('active');
    $('#registerForm').classList.remove('hidden');
    $('#loginForm').classList.add('hidden');
};

document.querySelectorAll('[data-demo]').forEach((btn) => {
    btn.onclick = () => {
        const role = btn.dataset.demo;
        $('#tabLogin').click();
        $('#loginForm').elements.username.value = role;
        $('#loginForm').elements.password.value = role;
    };
});

$('#loginForm').onsubmit = async (e) => {
    e.preventDefault();
    clearAlert();
    try {
        const res = await api('/api/auth/login', {
            method: 'POST',
            body: Object.fromEntries(new FormData(e.target))
        });
        setSession(res);
    } catch (err) {
        showAlert(err.message);
    }
};

$('#registerForm').onsubmit = async (e) => {
    e.preventDefault();
    clearAlert();
    try {
        const res = await api('/api/auth/register', {
            method: 'POST',
            body: Object.fromEntries(new FormData(e.target))
        });
        setSession(res);
    } catch (err) {
        showAlert(err.message);
    }
};

$('#logoutBtn').onclick = () => logout();

document.querySelectorAll('.pill').forEach((pill) => {
    pill.onclick = () => switchView(pill.dataset.view);
});

$('#searchBtn').onclick = () => loadEvents($('#searchInput').value.trim());

$('#searchInput').addEventListener('keydown', (e) => {
    if (e.key === 'Enter') {
        e.preventDefault();
        loadEvents($('#searchInput').value.trim());
    }
});

$('#newEventBtn').onclick = () => openEventForm(null);
$('#cancelEventFormBtn').onclick = () => $('#eventForm').classList.add('hidden');

$('#eventForm').onsubmit = async (e) => {
    e.preventDefault();
    clearAlert();
    const f = e.target;
    const id = f.elements.id.value;
    const payload = {
        name: f.elements.title.value,
        title: f.elements.title.value,
        venue: f.elements.venue.value,
        description: f.elements.description.value,
        eventDate: f.elements.eventDate.value,
        totalSeats: Number(f.elements.totalSeats.value),
        ticketPrice: Number(f.elements.price.value),
        price: Number(f.elements.price.value)
    };
    try {
        if (id) {
            await api(`/api/events/${id}`, { method: 'PUT', body: payload });
        } else {
            await api('/api/events', { method: 'POST', body: payload });
        }
        f.classList.add('hidden');
        await loadEvents($('#searchInput').value.trim());
    } catch (err) {
        showAlert(err.message);
    }
};

$('#refreshReservationsBtn').onclick = () => loadReservations();

$('#applyJwtBtn').onclick = () => {
    const token = $('#jwtRaw').value.trim();
    const decoded = parseJwt(token);
    if (!decoded) return showAlert('Invalid JWT format.');
    state.token = token;
    state.user = {
        username: decoded.sub || state.user?.username || '',
        role: (decoded.role || state.user?.role || '').replace(/^ROLE_/, '')
    };
    localStorage.setItem('tickethub_token', state.token);
    localStorage.setItem('tickethub_user', JSON.stringify(state.user));
    renderSession();
};

$('#tamperJwtBtn').onclick = () => {
    const parts = ($('#jwtRaw').value || '').split('.');
    if (parts.length !== 3) return showAlert('Need a valid 3-part JWT first.');
    const payload = parseJwt(parts.join('.')) || {};
    payload.role = payload.role === 'ADMIN' ? 'CUSTOMER' : 'ADMIN';
    parts[1] = btoa(JSON.stringify(payload)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
    $('#jwtRaw').value = parts.join('.');
    $('#jwtDecoded').textContent = JSON.stringify(payload, null, 2);
};

if (state.token && state.user) {
    renderSession();
}