// Shared client-side utilities for SafeSphere DMCS

const SafeSphere = (() => {
  const API_BASE = '';

  const BRAND_SVG = `
    <svg width="32" height="32" viewBox="0 0 36 36" fill="none" aria-hidden="true">
      <path d="M18 3L5 8.5V17.5C5 25.4 10.55 32.65 18 34.5C25.45 32.65 31 25.4 31 17.5V8.5L18 3Z"
            fill="#06B6D4" fill-opacity="0.2" stroke="#06B6D4" stroke-width="2.2"/>
      <circle cx="18" cy="14" r="2.6" fill="#06B6D4"/>
      <circle cx="12.5" cy="22" r="2.2" fill="#FFFFFF"/>
      <circle cx="23.5" cy="22" r="2.2" fill="#FFFFFF"/>
      <path d="M18 16.5L12.5 22M18 16.5L23.5 22M12.5 22H23.5" stroke="#67E8F9" stroke-width="1.6"/>
    </svg>
  `;

  function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
      .replaceAll('&', '&amp;')
      .replaceAll('<', '&lt;')
      .replaceAll('>', '&gt;')
      .replaceAll('"', '&quot;')
      .replaceAll("'", '&#39;');
  }

  async function apiFetch(path, options = {}) {
    const config = {
      credentials: 'same-origin',
      headers: {
        'Content-Type': 'application/json',
        ...(options.headers || {})
      },
      ...options
    };

    const response = await fetch(`${API_BASE}${path}`, config);
    const contentType = response.headers.get('content-type') || '';
    const data = contentType.includes('application/json')
      ? await response.json()
      : await response.text();

    if (!response.ok) {
      const msg = (data && data.message) || (data && data.error) || `Request failed (${response.status})`;
      const err = new Error(msg);
      err.status = response.status;
      err.data = data;
      throw err;
    }
    return data;
  }

  function formatRole(role) {
    switch (role) {
      case 'ADMINISTRATOR': return 'Administrator';
      case 'OPERATOR': return 'Operator';
      case 'VIEWER': return 'User';
      default: return role || 'User';
    }
  }

  function roleBadgeClass(role) {
    switch (role) {
      case 'ADMINISTRATOR': return 'status-critical';
      case 'OPERATOR': return 'status-info';
      default: return 'status-normal';
    }
  }

  function statusBadge(status) {
    const s = String(status || '').toUpperCase();
    if (['ACTIVE', 'OPERATIONAL', 'RESOLVED', 'NORMAL', 'LOW', 'VALID'].includes(s)) {
      if (s === 'ACTIVE' && status === 'ACTIVE_INCIDENT') {
        return `<span class="status-badge status-critical">Active</span>`;
      }
      const cls = s === 'RESOLVED' || s === 'OPERATIONAL' || s === 'NORMAL' || s === 'ACTIVE' || s === 'VALID'
        ? 'status-normal'
        : 'status-info';
      return `<span class="status-badge ${cls}">${escapeHtml(status)}</span>`;
    }
    if (['WARNING', 'DEGRADED', 'MEDIUM'].includes(s)) {
      return `<span class="status-badge status-warning">${escapeHtml(status)}</span>`;
    }
    if (['FAILED', 'CRITICAL', 'HIGH', 'CORRUPTED'].includes(s)) {
      return `<span class="status-badge status-critical">${escapeHtml(status)}</span>`;
    }
    return `<span class="status-badge status-info">${escapeHtml(status)}</span>`;
  }

  function showAlert(containerId, message, type = 'danger') {
    const el = document.getElementById(containerId);
    if (!el) return;
    el.innerHTML = `
      <div class="alert alert-${type} alert-dismissible fade show py-2 px-3 mb-3" role="alert">
        <span>${escapeHtml(message)}</span>
        <button type="button" class="btn-close btn-sm" data-bs-dismiss="alert" aria-label="Close"></button>
      </div>
    `;
  }

  function initPasswordToggles() {
    document.querySelectorAll('[data-toggle-password]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const targetId = btn.getAttribute('data-toggle-password');
        const input = document.getElementById(targetId);
        if (!input) return;
        const isPassword = input.type === 'password';
        input.type = isPassword ? 'text' : 'password';
        const icon = btn.querySelector('i');
        if (icon) {
          icon.className = isPassword ? 'bi bi-eye-slash' : 'bi bi-eye';
        }
        btn.setAttribute('aria-label', isPassword ? 'Hide password' : 'Show password');
      });
    });
  }

  function applyTheme(theme) {
    const selected = theme === 'dark' ? 'dark' : 'light';
    document.documentElement.dataset.theme = selected;
    try { localStorage.setItem('safesphere-theme', selected); } catch (_) {}
    const button = document.getElementById('themeToggleBtn');
    if (button) {
      const dark = selected === 'dark';
      button.innerHTML = `<i class="bi ${dark ? 'bi-sun' : 'bi-moon-stars'}"></i>`;
      button.setAttribute('aria-label', `Switch to ${dark ? 'light' : 'dark'} mode`);
      button.title = `Switch to ${dark ? 'light' : 'dark'} mode`;
    }
  }

  function installProfileModal(user) {
    if (!document.getElementById('profileModal')) {
      document.body.insertAdjacentHTML('beforeend', `
        <div class="modal fade" id="profileModal" tabindex="-1" aria-labelledby="profileModalTitle" aria-hidden="true">
          <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content">
              <form id="profileForm">
                <div class="modal-header">
                  <h2 class="modal-title h5" id="profileModalTitle">Edit profile</h2>
                  <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
                </div>
                <div class="modal-body">
                  <div id="profileAlert" aria-live="polite"></div>
                  <div class="mb-3"><label class="form-label" for="profileFullName">Full name</label><input class="form-control" id="profileFullName" required minlength="2" maxlength="120"></div>
                  <div class="mb-3"><label class="form-label" for="profileEmail">Email address</label><input class="form-control" id="profileEmail" type="email" readonly></div>
                  <div class="mb-3"><label class="form-label" for="profilePhone">Phone number</label><input class="form-control" id="profilePhone" required minlength="7" maxlength="30"></div>
                  <div class="mb-3"><label class="form-label" for="profileAltName">Alternate contact name</label><input class="form-control" id="profileAltName" maxlength="80"></div>
                  <div><label class="form-label" for="profileAltPhone">Alternate contact phone</label><input class="form-control" id="profileAltPhone" maxlength="30" type="tel"></div>
                </div>
                <div class="modal-footer">
                  <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Cancel</button>
                  <button type="submit" class="btn btn-cyan" id="saveProfileBtn">Save profile</button>
                </div>
              </form>
            </div>
          </div>
        </div>`);
    }

    const modal = new bootstrap.Modal(document.getElementById('profileModal'));
    document.getElementById('profileBtn')?.addEventListener('click', () => {
      document.getElementById('profileFullName').value = user.fullName || '';
      document.getElementById('profileEmail').value = user.email || '';
      document.getElementById('profilePhone').value = user.phone || '';
      document.getElementById('profileAltName').value = user.alternateContactName || '';
      document.getElementById('profileAltPhone').value = user.alternateContactPhone || '';
      document.getElementById('profileAlert').replaceChildren();
      modal.show();
    });

    document.getElementById('profileForm')?.addEventListener('submit', async (event) => {
      event.preventDefault();
      const button = document.getElementById('saveProfileBtn');
      button.disabled = true;
      try {
        user = await apiFetch('/api/auth/profile', {
          method: 'PUT',
          body: JSON.stringify({
            fullName: document.getElementById('profileFullName').value.trim(),
            phone: document.getElementById('profilePhone').value.trim()
            ,alternateContactName: document.getElementById('profileAltName').value.trim(),
            alternateContactPhone: document.getElementById('profileAltPhone').value.trim()
          })
        });
        document.querySelectorAll('.sidebar-user-name').forEach(el => { el.textContent = user.fullName; });
        document.querySelectorAll('.profile-button-name').forEach(el => { el.textContent = user.fullName; });
        const notice = document.createElement('div');
        notice.className = 'alert alert-success py-2';
        notice.textContent = 'Profile saved.';
        document.getElementById('profileAlert').replaceChildren(notice);
        setTimeout(() => modal.hide(), 500);
      } catch (error) {
        const notice = document.createElement('div');
        notice.className = 'alert alert-danger py-2';
        notice.textContent = error.message || 'Could not save profile.';
        document.getElementById('profileAlert').replaceChildren(notice);
      } finally {
        button.disabled = false;
      }
    });
  }

  async function initDashboardShell(activePage, pageTitle) {
    let savedTheme = 'light';
    try { savedTheme = localStorage.getItem('safesphere-theme') || 'light'; } catch (_) {}
    applyTheme(savedTheme);
    let user;
    try {
      user = await apiFetch('/api/auth/me');
    } catch (err) {
      window.location.href = '/login.html';
      return null;
    }

    const staffNavItems = [
      { id: 'main', href: '/dashboard-main.html', icon: 'bi-speedometer2', label: 'Main Dashboard' },
      { id: 'routing', href: '/dashboard-routing.html', icon: 'bi-diagram-3', label: 'Routing & Simulation' },
      { id: 'error', href: '/dashboard-error-congestion.html', icon: 'bi-shield-check', label: 'Error & Congestion' },
      { id: 'performance', href: '/dashboard-performance.html', icon: 'bi-bar-chart-line', label: 'Performance Analysis' }
    ];
    const navItems = user.role === 'VIEWER'
      ? [{ id: 'citizen', href: '/dashboard-citizen.html', icon: 'bi-house-heart', label: 'My Dashboard' }]
      : staffNavItems;
    const sectionLabels = {
      main: 'Response Operations',
      routing: 'Network Routing',
      error: 'Reliability Controls',
      performance: 'Performance Analytics'
      ,citizen: 'Citizen Services'
    };

    const sidebarEl = document.getElementById('sidebar-container');
    if (sidebarEl) {
      sidebarEl.innerHTML = `
        <div class="sidebar-backdrop" id="sidebarBackdrop"></div>
        <aside class="sidebar" id="appSidebar" data-section="${activePage}" aria-label="Dashboard navigation">
          <div class="sidebar-brand">
            <a href="/dashboard-main.html" class="d-flex align-items-center gap-2 text-decoration-none text-white">
              ${BRAND_SVG}
              <div>
                <div class="fw-bold fs-5 lh-1">SafeSphere</div>
                <small class="text-info opacity-75" style="font-size: 0.72rem;">${sectionLabels[activePage]}</small>
              </div>
            </a>
          </div>
          <nav class="sidebar-nav">
            <div class="text-uppercase text-white-50 px-2 mb-2" style="font-size: 0.7rem; letter-spacing: 0.08em;">
              ${sectionLabels[activePage]}
            </div>
            ${navItems.map(item => `
              <a href="${item.href}" class="sidebar-link ${item.id === activePage ? 'active' : ''}">
                <i class="bi ${item.icon}"></i>
                <span>${item.label}</span>
              </a>
            `).join('')}
          </nav>
          <div class="sidebar-footer">
            <div class="fw-semibold text-white mb-1 sidebar-user-name">${escapeHtml(user.fullName)}</div>
            <div class="mb-2">${escapeHtml(user.email)}</div>
            <span class="status-badge ${roleBadgeClass(user.role)}">${formatRole(user.role)}</span>
          </div>
        </aside>
      `;
    }

    const topbarEl = document.getElementById('topbar-container');
    if (topbarEl) {
      topbarEl.innerHTML = `
        <header class="topbar">
          <div class="d-flex align-items-center gap-2">
            <button class="btn btn-outline-secondary btn-sm d-lg-none" id="mobileMenuBtn" type="button" aria-label="Toggle navigation">
              <i class="bi bi-list fs-5"></i>
            </button>
            <div>
              <h1 class="h5 mb-0 fw-bold text-navy">${escapeHtml(pageTitle)}</h1>
              <small class="text-muted">Connecting People. Coordinating Response. Saving Lives.</small>
            </div>
          </div>
          <div class="d-flex align-items-center gap-2 flex-wrap">
            <span class="sim-banner">
              <i class="bi bi-info-circle me-1"></i>Simulated network data
            </span>
            <span class="status-badge ${roleBadgeClass(user.role)}">
              <i class="bi bi-person-badge"></i> ${formatRole(user.role)}
            </span>
            <button class="btn btn-outline-secondary btn-sm" id="themeToggleBtn" type="button" aria-label="Switch theme"></button>
            <button class="btn btn-outline-secondary btn-sm d-inline-flex align-items-center gap-2" id="profileBtn" type="button" aria-label="Edit profile">
              <i class="bi bi-person-circle fs-5"></i><span class="profile-button-name">${escapeHtml(user.fullName)}</span>
            </button>
            <button class="btn btn-outline-danger btn-sm" id="logoutBtn" type="button">
              <i class="bi bi-box-arrow-right me-1"></i>Sign out
            </button>
          </div>
        </header>
      `;
    }

    document.getElementById('themeToggleBtn')?.addEventListener('click', () => {
      applyTheme(document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark');
    });
    applyTheme(document.documentElement.dataset.theme || 'light');
    installProfileModal(user);

    // Mobile sidebar toggle
    const mobileBtn = document.getElementById('mobileMenuBtn');
    const sidebar = document.getElementById('appSidebar');
    const backdrop = document.getElementById('sidebarBackdrop');
    if (mobileBtn && sidebar && backdrop) {
      const toggle = () => {
        sidebar.classList.toggle('open');
        backdrop.classList.toggle('show');
      };
      mobileBtn.addEventListener('click', toggle);
      backdrop.addEventListener('click', toggle);
    }

    // Logout action
    const logoutBtn = document.getElementById('logoutBtn');
    if (logoutBtn) {
      logoutBtn.addEventListener('click', async () => {
        try {
          await apiFetch('/api/auth/logout', { method: 'POST' });
        } catch (_) {
          // Ignore and redirect to login
        }
      window.location.href = '/login.html';
      });
    }

    const roleHome = {
      ADMINISTRATOR: ['Operations overview', 'Good day', 'Review every reported incident, account change, and operator action. Keep pending incidents assigned and notify the response team when attention is needed.'],
      OPERATOR: ['Response desk', 'Welcome back', 'Review incoming reports, inspect the network route, and resolve an incident only after confirming a reachable response path.'],
      VIEWER: ['Community reporting', 'Welcome', 'Report an incident you encounter, then follow its status here while the response team reviews and handles it.']
    }[user.role] || ['Operations', 'Welcome', 'Review the latest response activity.'];
    const pageFocus = {
      main: 'Incident queue and response overview',
      routing: 'Route planning and network availability',
      error: 'Message integrity and traffic recovery tools',
      performance: 'Network delivery and performance trends'
    }[activePage] || 'Response workspace';
    const greeting = document.createElement('section');
    greeting.className = 'role-greeting panel-card mb-4';
    greeting.innerHTML = `<div class="panel-body d-flex flex-wrap justify-content-between align-items-center gap-3"><div><div class="text-uppercase small fw-bold text-info mb-1">${escapeHtml(roleHome[0])} · ${escapeHtml(pageFocus)}</div><h2 class="h4 fw-bold text-navy mb-1">${escapeHtml(roleHome[1])}, ${escapeHtml((user.fullName || '').split(' ')[0])}</h2><p class="text-muted mb-0">${escapeHtml(roleHome[2])}</p></div><div class="role-workflow-pill"><i class="bi bi-shield-check me-2"></i>${user.role === 'VIEWER' ? 'Report · Track' : user.role === 'OPERATOR' ? 'Review · Route · Resolve' : 'Oversee · Manage · Notify'}</div></div>`;
    const content = document.querySelector('.content-container');
    const alert = document.getElementById('pageAlert');
    if (content && alert) alert.insertAdjacentElement('afterend', greeting);

    // User accounts can report incidents but cannot operate simulations.
    if (user.role === 'VIEWER') {
      document.querySelectorAll('[data-requires-operator]').forEach((el) => {
        if (el.tagName === 'BUTTON' || el.tagName === 'INPUT' || el.tagName === 'SELECT') {
          el.disabled = true;
          el.title = 'Simulation controls are available to Operators and Administrators';
        }
      });
      const viewerBanner = document.getElementById('viewerReadOnlyNotice');
      if (viewerBanner) {
        viewerBanner.classList.remove('d-none');
        viewerBanner.innerHTML = '<i class="bi bi-info-circle me-2"></i><strong>User access:</strong> You can report and track incidents. Routing, network controls, and simulations are reserved for response staff.';
      }
    }

    return user;
  }

  function formatDateTime(isoStr) {
    if (!isoStr) return '-';
    const d = new Date(isoStr);
    if (Number.isNaN(d.getTime())) return isoStr;
    return d.toLocaleString();
  }

  return {
    BRAND_SVG,
    escapeHtml,
    apiFetch,
    formatRole,
    statusBadge,
    showAlert,
    initPasswordToggles,
    initDashboardShell,
    formatDateTime
  };
})();
