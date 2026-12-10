document.addEventListener('DOMContentLoaded', async () => {
  const user = await SafeSphere.initDashboardShell('citizen', 'My Dashboard');
  if (!user) return;
  if (user.role !== 'VIEWER') { window.location.replace('/dashboard-main.html'); return; }

  let incidents = [];
  const map = L.map('incidentMap').setView([20, 0], 2);
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 19, attribution: '&copy; OpenStreetMap contributors' }).addTo(map);
  let marker = null;
  function setLocation(lat, lng) {
    document.getElementById('reportLat').value = Number(lat).toFixed(6);
    document.getElementById('reportLng').value = Number(lng).toFixed(6);
    if (marker) marker.setLatLng([lat, lng]); else marker = L.marker([lat, lng], { draggable: true }).addTo(map);
    marker.on('dragend', () => { const p = marker.getLatLng(); setLocation(p.lat, p.lng); });
  }
  map.on('click', e => setLocation(e.latlng.lat, e.latlng.lng));
  document.getElementById('useGps').addEventListener('click', () => {
    const status = document.getElementById('gpsStatus');
    if (!navigator.geolocation) { status.textContent = 'Location is not supported by this browser.'; return; }
    status.textContent = 'Requesting location permission…';
    navigator.geolocation.getCurrentPosition(pos => {
      const { latitude, longitude } = pos.coords; setLocation(latitude, longitude); map.setView([latitude, longitude], 16);
      status.textContent = 'Location selected. Check the marker before submitting.';
    }, err => { status.textContent = err.code === 1 ? 'Location permission was denied.' : 'Could not get your location. Enter the address manually.'; }, { enableHighAccuracy: true, timeout: 12000 });
  });

  async function loadIncidents() {
    try {
      incidents = await SafeSphere.apiFetch('/api/incidents');
      document.getElementById('myTotal').textContent = incidents.length;
      document.getElementById('myActive').textContent = incidents.filter(i => !['RESOLVED','CANCELLED'].includes(i.status)).length;
      document.getElementById('myResolved').textContent = incidents.filter(i => i.status === 'RESOLVED').length;
      const list = document.getElementById('incidentList');
      list.innerHTML = incidents.length ? incidents.map(i => `<div class="col-md-6"><article class="border rounded-3 p-3 h-100"><div class="d-flex justify-content-between gap-2"><strong>${SafeSphere.escapeHtml(i.title)}</strong>${SafeSphere.statusBadge(i.status)}</div><div class="small text-muted mt-2">${SafeSphere.escapeHtml(i.incidentType || 'OTHER')} · ${SafeSphere.escapeHtml(i.address || i.locationNode)} · ${SafeSphere.escapeHtml(SafeSphere.formatDateTime(i.createdAt))}</div><p class="mb-2 mt-2">${SafeSphere.escapeHtml(i.description)}</p><button class="btn btn-sm btn-outline-primary track-btn" data-id="${i.id}">Track</button>${['ACTIVE','SUBMITTED','VERIFIED'].includes(i.status) ? `<button class="btn btn-sm btn-outline-danger ms-1 cancel-btn" data-id="${i.id}">Cancel</button><button class="btn btn-sm btn-outline-secondary ms-1 correct-btn" data-id="${i.id}">Correct location</button>` : ''}${i.status === 'RESOLVED' ? `<div class="mt-3"><label class="form-label small">Feedback</label><div class="input-group input-group-sm"><input class="form-control feedback-input" data-id="${i.id}" value="${SafeSphere.escapeHtml(i.resolutionFeedback || '')}" placeholder="Share optional feedback"><button class="btn btn-outline-primary feedback-btn" data-id="${i.id}">Save</button></div></div>` : ''}</article></div>`).join('') : '<div class="col-12 text-muted">No reports yet. Use Report Emergency to submit one.</div>';
      const sel = document.getElementById('trackSelect');
      sel.innerHTML = incidents.map(i => `<option value="${i.id}">#${i.id} · ${SafeSphere.escapeHtml(i.title)}</option>`).join('');
      if (incidents.length) await loadTimeline(incidents[0].id);
      bindIncidentActions();
    } catch (e) { SafeSphere.showAlert('pageAlert', e.message, 'danger'); }
  }
  async function loadTimeline(id) {
    const incident = incidents.find(i => String(i.id) === String(id));
    const summary = document.getElementById('trackSummary');
    const timeline = document.getElementById('trackTimeline');
    if (!incident) { summary.textContent = 'Select one of your reports to see its current status.'; timeline.innerHTML = ''; return; }
    summary.innerHTML = `<strong>${SafeSphere.escapeHtml(incident.title)}</strong> · ${SafeSphere.statusBadge(incident.status)}<div class="small text-muted mt-1">Assigned responder and acceptance details will appear here when recorded by response staff.</div>`;
    try {
      const events = await SafeSphere.apiFetch(`/api/incidents/${id}/timeline`);
      timeline.innerHTML = events.map(e => `<div class="timeline-item"><strong>${SafeSphere.escapeHtml(e.title)}</strong><div>${SafeSphere.escapeHtml(e.details)}</div><small class="text-muted">${SafeSphere.escapeHtml(SafeSphere.formatDateTime(e.occurredAt))}</small></div>`).join('');
    } catch (e) { timeline.textContent = e.message; }
  }
  function bindIncidentActions() {
    document.querySelectorAll('.track-btn').forEach(b => b.onclick = () => { document.getElementById('trackSelect').value = b.dataset.id; loadTimeline(b.dataset.id); document.getElementById('trackEmergency').scrollIntoView({ behavior: 'smooth' }); });
    document.querySelectorAll('.cancel-btn').forEach(b => b.onclick = async () => { if (!confirm('Cancel this report?')) return; try { await SafeSphere.apiFetch(`/api/incidents/${b.dataset.id}/cancel`, { method: 'POST' }); await loadIncidents(); } catch(e) { SafeSphere.showAlert('pageAlert', e.message); } });
    document.querySelectorAll('.correct-btn').forEach(b => b.onclick = async () => { const i=incidents.find(x=>String(x.id)===b.dataset.id); const address=prompt('Correct address:',i.address||''); if(address===null)return; try { await SafeSphere.apiFetch(`/api/incidents/${b.dataset.id}/citizen-location`,{method:'PUT',body:JSON.stringify({address,landmark:i.landmark,locality:i.locality,latitude:i.latitude,longitude:i.longitude})}); await loadIncidents(); } catch(e){SafeSphere.showAlert('pageAlert',e.message);} });
    document.querySelectorAll('.feedback-btn').forEach(b => b.onclick = async () => { const input=document.querySelector(`.feedback-input[data-id="${b.dataset.id}"]`); try { await SafeSphere.apiFetch(`/api/incidents/${b.dataset.id}/feedback`,{method:'PUT',body:JSON.stringify({feedback:input.value})}); SafeSphere.showAlert('pageAlert','Feedback saved.','success'); } catch(e){SafeSphere.showAlert('pageAlert',e.message);} });
  }
  document.getElementById('trackSelect').addEventListener('change', e => loadTimeline(e.target.value));
  document.getElementById('refreshCitizen').addEventListener('click', loadIncidents);

  document.getElementById('citizenReport').addEventListener('submit', async e => {
    e.preventDefault();
    const file = document.getElementById('reportPhoto').files[0];
    if (file && (!file.type.startsWith('image/') || file.size > 1024 * 1024)) { SafeSphere.showAlert('pageAlert','Choose an image smaller than 1 MB.'); return; }
    const send = async photoDataUrl => {
      const address=document.getElementById('reportAddress').value.trim();
      const payload={ title:`${document.getElementById('reportType').value} emergency`, description:document.getElementById('reportDescription').value.trim(), severity:document.getElementById('reportSeverity').value, status:'ACTIVE', locationNode:document.getElementById('reportLocality').value.trim()||address, incidentType:document.getElementById('reportType').value.toUpperCase(), address, landmark:document.getElementById('reportLandmark').value.trim(), locality:document.getElementById('reportLocality').value.trim(), latitude:document.getElementById('reportLat').value?Number(document.getElementById('reportLat').value):null, longitude:document.getElementById('reportLng').value?Number(document.getElementById('reportLng').value):null, photoDataUrl };
      try { await SafeSphere.apiFetch('/api/incidents',{method:'POST',body:JSON.stringify(payload)}); e.target.reset(); if(marker){map.removeLayer(marker);marker=null;} SafeSphere.showAlert('pageAlert','Your report was submitted. You can follow it in My Incidents.','success'); await loadIncidents(); document.getElementById('myIncidents').scrollIntoView({behavior:'smooth'}); }
      catch(err){SafeSphere.showAlert('pageAlert',err.message);}
    };
    if (file) { const reader=new FileReader(); reader.onload=()=>send(reader.result); reader.onerror=()=>SafeSphere.showAlert('pageAlert','Could not read the selected photo.'); reader.readAsDataURL(file); } else send(null);
  });

  async function loadNotifications() {
    try { const notes=await SafeSphere.apiFetch('/api/notifications'); document.getElementById('unreadCount').textContent=notes.filter(n=>!n.read).length;
      document.getElementById('notificationList').innerHTML=notes.length?notes.map(n=>`<div class="border rounded-3 p-3 mb-2 ${n.read?'':'border-primary bg-light'}"><div class="d-flex justify-content-between gap-2"><strong>${SafeSphere.escapeHtml(n.incidentTitle)}</strong><small>${SafeSphere.escapeHtml(SafeSphere.formatDateTime(n.createdAt))}</small></div><div>${SafeSphere.escapeHtml(n.message)}</div>${n.read?'<span class="small text-muted">Read</span>':`<button class="btn btn-sm btn-outline-primary mt-2 mark-read" data-id="${n.id}">Mark as read</button>`}</div>`).join(''):'<p class="text-muted">No notifications yet.</p>';
      document.querySelectorAll('.mark-read').forEach(b=>b.onclick=async()=>{try{await SafeSphere.apiFetch(`/api/notifications/${b.dataset.id}/read`,{method:'POST'});await loadNotifications();}catch(e){SafeSphere.showAlert('pageAlert',e.message);}});
    } catch(e){SafeSphere.showAlert('pageAlert',e.message);}
  }
  document.getElementById('refreshNotes').addEventListener('click',loadNotifications);
  document.getElementById('contactForm').addEventListener('submit', async e=>{e.preventDefault();await saveProfile();});
  document.getElementById('profileDetails').addEventListener('submit', async e=>{e.preventDefault();await saveProfile();});
  async function saveProfile(){try{const me=await SafeSphere.apiFetch('/api/auth/profile',{method:'PUT',body:JSON.stringify({fullName:document.getElementById('profileName').value.trim(),phone:document.getElementById('profilePhone').value.trim(),alternateContactName:document.getElementById('alternateName').value.trim(),alternateContactPhone:document.getElementById('alternatePhone').value.trim()})});SafeSphere.showAlert('pageAlert','Profile and alternate contact saved.','success');document.querySelectorAll('.sidebar-user-name,.profile-button-name').forEach(x=>x.textContent=me.fullName);}catch(e){SafeSphere.showAlert('pageAlert',e.message);}}
  document.getElementById('profileName').value=user.fullName||''; document.getElementById('profileEmail').value=user.email||''; document.getElementById('profilePhone').value=user.phone||''; document.getElementById('alternateName').value=user.alternateContactName||''; document.getElementById('alternatePhone').value=user.alternateContactPhone||'';
  await loadIncidents(); await loadNotifications();
});
