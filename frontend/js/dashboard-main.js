// Dashboard 1: Main Dashboard logic

document.addEventListener('DOMContentLoaded', async () => {
  const user = await SafeSphere.initDashboardShell('main', 'Main Dashboard');
  if (!user) return;

  const canModify = user.role === 'ADMINISTRATOR';
  const canReport = true;
  const isOperator = user.role === 'OPERATOR';
  const isAdmin = user.role === 'ADMINISTRATOR';
  const incidentModal = new bootstrap.Modal(document.getElementById('incidentModal'));
  let cachedIncidents = [];
  let cachedNodes = [];

  async function loadDashboard() {
    try {
      const data = await SafeSphere.apiFetch('/api/dashboard/summary');
      cachedNodes = data.nodes || [];
      cachedIncidents = data.incidents || [];

      document.getElementById('statTotalNodes').textContent = data.totalNodes ?? 0;
      document.getElementById('statActiveLinks').textContent = data.activeLinks ?? 0;
      document.getElementById('statFailedLinks').textContent = data.failedLinks ?? 0;
      document.getElementById('statTotalIncidents').textContent = data.totalIncidents ?? 0;
      document.getElementById('statActiveIncidents').textContent = data.activeIncidents ?? 0;
      document.getElementById('statResolvedIncidents').textContent = data.resolvedIncidents ?? 0;
      document.getElementById('statNetworkStatus').innerHTML = SafeSphere.statusBadge(data.networkStatus);

      renderNodes(cachedNodes);
      renderIncidents(cachedIncidents);
      renderActivities(data.recentActivities || []);
      populateNodeSelect(cachedNodes);
    } catch (err) {
      SafeSphere.showAlert('pageAlert', `Failed to load dashboard: ${err.message}`, 'danger');
    }
  }

  function populateNodeSelect(nodes) {
    const select = document.getElementById('incidentNode');
    select.innerHTML = nodes
      .map(n => `<option value="${SafeSphere.escapeHtml(n.name)}">${SafeSphere.escapeHtml(n.name)} (${SafeSphere.escapeHtml(n.code)})</option>`)
      .join('');
  }

  function renderNodes(nodes) {
    const tbody = document.getElementById('nodesTableBody');
    if (!nodes.length) {
      tbody.innerHTML = '<tr><td colspan="4" class="text-center text-muted py-3">No nodes found.</td></tr>';
      return;
    }
    tbody.innerHTML = nodes.map(n => `
      <tr>
        <td class="fw-semibold">${SafeSphere.escapeHtml(n.name)}</td>
        <td><span class="badge bg-light text-dark border">${SafeSphere.escapeHtml(n.code)}</span></td>
        <td>${SafeSphere.escapeHtml(n.nodeType)}</td>
        <td>${SafeSphere.statusBadge(n.status)}</td>
      </tr>
    `).join('');
  }

  function renderIncidents(incidents) {
    const tbody = document.getElementById('incidentsTableBody');
    if (!incidents.length) {
      tbody.innerHTML = '<tr><td colspan="5" class="text-center text-muted py-3">No simulated incidents recorded.</td></tr>';
      return;
    }
    tbody.innerHTML = incidents.map(inc => {
      const statusHtml = inc.status === 'ACTIVE'
        ? '<span class="status-badge status-warning">Pending</span>'
        : '<span class="status-badge status-normal">Resolved</span>';
      const node = cachedNodes.find(n => n.name === inc.locationNode);
      const actionBtn = canModify
        ? `<button class="btn btn-outline-primary btn-sm edit-incident-btn" data-id="${inc.id}">Manage</button>${inc.status === 'ACTIVE' ? `<button class="btn btn-outline-warning btn-sm notify-operators-btn ms-1" data-id="${inc.id}"><i class="bi bi-bell me-1"></i>Notify Operators</button>` : ''}`
        : isOperator && inc.status === 'ACTIVE'
          ? `<a class="btn btn-cyan btn-sm" href="/dashboard-routing.html?incidentId=${encodeURIComponent(inc.id)}&destinationCode=${encodeURIComponent(node?.code || '')}">Plan response route</a>`
          : '<span class="text-muted">Track status</span>';
      return `
        <tr>
          <td>
            <div class="fw-semibold">${SafeSphere.escapeHtml(inc.title)}</div>
            <div class="text-muted" style="font-size: 0.78rem;">${SafeSphere.escapeHtml(inc.description)}</div>
          </td>
          <td>${SafeSphere.escapeHtml(inc.locationNode)}</td>
          <td>${SafeSphere.statusBadge(inc.severity)}</td>
          <td>${statusHtml}</td>
          <td class="text-end">${actionBtn}</td>
        </tr>
      `;
    }).join('');

    document.querySelectorAll('.edit-incident-btn').forEach(btn => {
      btn.addEventListener('click', () => {
        const inc = cachedIncidents.find(i => String(i.id) === btn.dataset.id);
        if (!inc) return;
        document.getElementById('incidentModalLabel').textContent = 'Manage Incident';
        document.getElementById('incidentId').value = inc.id;
        document.getElementById('incidentTitle').value = inc.title;
        document.getElementById('incidentNode').value = inc.locationNode;
        document.getElementById('incidentSeverity').value = inc.severity;
        document.getElementById('incidentStatus').value = inc.status;
        document.getElementById('incidentDescription').value = inc.description;
        incidentModal.show();
      });
    });
    document.querySelectorAll('.notify-operators-btn').forEach(btn => btn.addEventListener('click', async () => {
      btn.disabled = true;
      try {
        const notified = await SafeSphere.apiFetch(`/api/incidents/${btn.dataset.id}/notify-operators`, { method: 'POST' });
        SafeSphere.showAlert('pageAlert', `Pending incident sent to ${notified} active Operator account(s).`, 'success');
        await loadDashboard();
      } catch (err) {
        btn.disabled = false;
        SafeSphere.showAlert('pageAlert', err.message, 'danger');
      }
    }));
  }

  function renderActivities(activities) {
    const tbody = document.getElementById('activitiesTableBody');
    if (!activities.length) {
      tbody.innerHTML = '<tr><td colspan="4" class="text-center text-muted py-3">No recent activity logged.</td></tr>';
      return;
    }
    tbody.innerHTML = activities.map(act => `
      <tr>
        <td class="text-nowrap">${SafeSphere.escapeHtml(SafeSphere.formatDateTime(act.createdAt))}</td>
        <td><span class="badge bg-secondary bg-opacity-10 text-dark">${SafeSphere.escapeHtml(act.category)}</span></td>
        <td>${SafeSphere.escapeHtml(act.actorEmail)}</td>
        <td>${SafeSphere.escapeHtml(act.message)}</td>
      </tr>
    `).join('');
  }

  document.getElementById('openCreateIncidentBtn').addEventListener('click', () => {
    document.getElementById('incidentModalLabel').textContent = 'Create Simulated Incident';
    document.getElementById('incidentForm').reset();
    document.getElementById('incidentId').value = '';
    document.getElementById('incidentStatus').value = 'ACTIVE';
    document.getElementById('incidentStatus').closest('.col-6').classList.toggle('d-none', !isAdmin);
    document.getElementById('incidentSeverity').closest('.col-6').classList.toggle('col-12', !isAdmin);
    if (cachedNodes.length) {
      document.getElementById('incidentNode').value = cachedNodes[0].name;
    }
  });

  document.getElementById('incidentForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const id = document.getElementById('incidentId').value;
    if (id && !canModify) return;
    if (!id && !canReport) return;
    const payload = {
      title: document.getElementById('incidentTitle').value.trim(),
      locationNode: document.getElementById('incidentNode').value,
      severity: document.getElementById('incidentSeverity').value,
      status: isAdmin ? document.getElementById('incidentStatus').value : 'ACTIVE',
      description: document.getElementById('incidentDescription').value.trim()
    };

    try {
      if (id) {
        await SafeSphere.apiFetch(`/api/incidents/${id}`, {
          method: 'PUT',
          body: JSON.stringify(payload)
        });
        SafeSphere.showAlert('pageAlert', 'Incident updated successfully.', 'success');
      } else {
        await SafeSphere.apiFetch('/api/incidents', {
          method: 'POST',
          body: JSON.stringify(payload)
        });
        SafeSphere.showAlert('pageAlert', user.role === 'VIEWER' ? 'Incident report submitted. You can follow its status below.' : 'Incident added to the response queue.', 'success');
      }
      incidentModal.hide();
      await loadDashboard();
    } catch (err) {
      SafeSphere.showAlert('pageAlert', err.message, 'danger');
    }
  });

  document.getElementById('refreshDashboardBtn').addEventListener('click', loadDashboard);

  async function loadOperatorInbox() {
    if (!isOperator) return;
    const panel = document.getElementById('operatorInboxPanel');
    panel.classList.remove('d-none');
    try {
      const notifications = await SafeSphere.apiFetch('/api/notifications');
      document.getElementById('operatorInboxBody').innerHTML = notifications.length
        ? notifications.map(note => `<div class="alert alert-warning py-2 mb-2"><div class="d-flex justify-content-between gap-2"><strong>${SafeSphere.escapeHtml(note.incidentTitle)}</strong><small>${SafeSphere.escapeHtml(SafeSphere.formatDateTime(note.createdAt))}</small></div><div>${SafeSphere.escapeHtml(note.message)}</div></div>`).join('')
        : '<span class="text-muted">No new Administrator notices. Pending reports remain visible in the incident queue.</span>';
    } catch (err) { SafeSphere.showAlert('pageAlert', `Could not load response inbox: ${err.message}`, 'danger'); }
  }
  document.getElementById('refreshNotificationsBtn')?.addEventListener('click', loadOperatorInbox);

  // Admin User Management
  async function loadUsers() {
    if (!isAdmin) return;
    document.getElementById('adminUserPanel').classList.remove('d-none');
    try {
      const users = await SafeSphere.apiFetch('/api/users');
      const tbody = document.getElementById('usersTableBody');
      tbody.innerHTML = users.map(u => {
        const isSelf = u.id === user.id;
        return `
          <tr>
            <td class="fw-semibold">${SafeSphere.escapeHtml(u.fullName)}</td>
            <td>${SafeSphere.escapeHtml(u.email)}</td>
            <td>${SafeSphere.escapeHtml(u.phone)}</td>
            <td>
              <select class="form-select form-select-sm user-role-select" data-id="${u.id}" ${isSelf ? 'disabled' : ''}>
                <option value="ADMINISTRATOR" ${u.role === 'ADMINISTRATOR' ? 'selected' : ''}>Administrator</option>
                <option value="OPERATOR" ${u.role === 'OPERATOR' ? 'selected' : ''}>Operator</option>
                <option value="VIEWER" ${u.role === 'VIEWER' ? 'selected' : ''}>User</option>
              </select>
            </td>
            <td>
              <span class="status-badge ${u.enabled ? 'status-normal' : 'status-critical'}">
                ${u.enabled ? 'Enabled' : 'Disabled'}
              </span>
            </td>
            <td class="text-end text-nowrap">
              <button class="btn btn-outline-secondary btn-sm toggle-user-btn" data-id="${u.id}" data-enabled="${u.enabled}" ${isSelf ? 'disabled' : ''}>
                ${u.enabled ? 'Disable' : 'Enable'}
              </button>
              <button class="btn btn-outline-danger btn-sm delete-user-btn ms-1" data-id="${u.id}" ${isSelf ? 'disabled' : ''}>
                <i class="bi bi-trash"></i>
              </button>
            </td>
          </tr>
        `;
      }).join('');

      document.querySelectorAll('.user-role-select').forEach(sel => {
        sel.addEventListener('change', async () => {
          try {
            await SafeSphere.apiFetch(`/api/users/${sel.dataset.id}/role`, {
              method: 'PUT',
              body: JSON.stringify({ role: sel.value })
            });
            SafeSphere.showAlert('pageAlert', 'User role updated.', 'success');
            await loadDashboard();
          } catch (err) {
            SafeSphere.showAlert('pageAlert', err.message, 'danger');
            await loadUsers();
          }
        });
      });

      document.querySelectorAll('.toggle-user-btn').forEach(btn => {
        btn.addEventListener('click', async () => {
          const currentlyEnabled = btn.dataset.enabled === 'true';
          try {
            await SafeSphere.apiFetch(`/api/users/${btn.dataset.id}/status`, {
              method: 'PUT',
              body: JSON.stringify({ enabled: !currentlyEnabled })
            });
            await loadUsers();
            await loadDashboard();
          } catch (err) {
            SafeSphere.showAlert('pageAlert', err.message, 'danger');
          }
        });
      });

      document.querySelectorAll('.delete-user-btn').forEach(btn => {
        btn.addEventListener('click', async () => {
          if (!confirm('Delete this user account?')) return;
          try {
            await SafeSphere.apiFetch(`/api/users/${btn.dataset.id}`, { method: 'DELETE' });
            SafeSphere.showAlert('pageAlert', 'User deleted.', 'success');
            await loadUsers();
            await loadDashboard();
          } catch (err) {
            SafeSphere.showAlert('pageAlert', err.message, 'danger');
          }
        });
      });
    } catch (err) {
      SafeSphere.showAlert('pageAlert', `Failed to load users: ${err.message}`, 'danger');
    }
  }

  await loadDashboard();
  await loadOperatorInbox();
  await loadUsers();
});
