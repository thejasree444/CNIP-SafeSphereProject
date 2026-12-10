// Dashboard 2: Routing & Network Simulation

document.addEventListener('DOMContentLoaded', async () => {
  const user = await SafeSphere.initDashboardShell('routing', 'Routing & Network Simulation');
  if (!user) return;

  const canModify = user.role === 'ADMINISTRATOR' || user.role === 'OPERATOR';
  const query = new URLSearchParams(window.location.search);
  const incidentId = query.get('incidentId');
  const incidentDestination = query.get('destinationCode');
  let topology = { nodes: [], links: [] };
  let highlightedEdges = new Set();

  // Fixed canvas coordinates for clean 6-node layout
  const fallbackPositions = {
    ECC: { x: 320, y: 70 },
    POL: { x: 120, y: 150 },
    FIR: { x: 520, y: 150 },
    AMB: { x: 160, y: 290 },
    FRT: { x: 320, y: 220 },
    SHL: { x: 490, y: 290 }
  };

  function edgeKey(a, b) {
    return [a, b].sort().join('--');
  }

  async function loadTopology() {
    try {
      topology = await SafeSphere.apiFetch('/api/network/topology');
      populateNodeDropdowns(topology.nodes);
      renderTopologySvg();
      renderLinksTable();
    } catch (err) {
      SafeSphere.showAlert('pageAlert', `Failed to load topology: ${err.message}`, 'danger');
    }
  }

  async function loadLatestSnapshot() {
    try {
      const snap = await SafeSphere.apiFetch('/api/routing/latest');
      if (snap.dijkstra) {
        applyRouteHighlight(snap.dijkstra.path || []);
        renderRouteBox(snap.dijkstra);
      }
      if (snap.dvr) {
        renderRoutingTable(snap.dvr);
      }
      if (snap.traffic) {
        renderTrafficResult(snap.traffic);
      }
    } catch (_) {
      // Optional baseline if none stored yet
    }
  }

  function populateNodeDropdowns(nodes) {
    const src = document.getElementById('sourceNodeSelect');
    const dst = document.getElementById('destNodeSelect');
    const prevSrc = src.value;
    const prevDst = dst.value;

    const options = nodes
      .map(n => `<option value="${SafeSphere.escapeHtml(n.code)}">${SafeSphere.escapeHtml(n.name)} (${SafeSphere.escapeHtml(n.code)})</option>`)
      .join('');
    src.innerHTML = options;
    dst.innerHTML = options;

    if (prevSrc) src.value = prevSrc;
    else if (nodes.length) src.value = nodes[0].code;

    if (prevDst) dst.value = prevDst;
    else if (nodes.length > 1) dst.value = nodes[nodes.length - 1].code;
    if (incidentDestination && nodes.some(n => n.code === incidentDestination)) {
      dst.value = incidentDestination;
      src.value = nodes.some(n => n.code === 'ECC') ? 'ECC' : nodes[0]?.code;
    }
  }

  function getCoords(node) {
    if (node.posX && node.posY) return { x: node.posX, y: node.posY };
    return fallbackPositions[node.code] || { x: 320, y: 180 };
  }

  function renderTopologySvg() {
    const svg = document.getElementById('topologySvg');
    const nodeByCode = {};
    topology.nodes.forEach(n => { nodeByCode[n.code] = n; });

    const edgesMarkup = topology.links.map(link => {
      const n1 = nodeByCode[link.sourceCode];
      const n2 = nodeByCode[link.targetCode];
      if (!n1 || !n2) return '';
      const p1 = getCoords(n1);
      const p2 = getCoords(n2);
      const isHighlighted = highlightedEdges.has(edgeKey(link.sourceCode, link.targetCode));
      const isFailed = link.status === 'FAILED';

      const stroke = isFailed ? '#dc2626' : (isHighlighted ? '#06b6d4' : '#16a34a');
      const strokeWidth = isHighlighted ? 4.5 : 2.5;
      const dash = isFailed ? '6,5' : 'none';
      const midX = (p1.x + p2.x) / 2;
      const midY = (p1.y + p2.y) / 2;

      return `
        <line x1="${p1.x}" y1="${p1.y}" x2="${p2.x}" y2="${p2.y}"
              stroke="${stroke}" stroke-width="${strokeWidth}" stroke-dasharray="${dash}" />
        <rect x="${midX - 18}" y="${midY - 10}" width="36" height="18" rx="4" fill="#ffffff" stroke="${stroke}" stroke-width="1"/>
        <text x="${midX}" y="${midY + 3}" text-anchor="middle" font-size="10" font-weight="700" fill="${isFailed ? '#dc2626' : '#0b1f3a'}">
          ${isFailed ? 'DOWN' : `C:${link.cost}`}
        </text>
      `;
    }).join('');

    const nodesMarkup = topology.nodes.map(node => {
      const p = getCoords(node);
      return `
        <g>
          <circle cx="${p.x}" cy="${p.y}" r="24" fill="#0b1f3a" stroke="#06b6d4" stroke-width="3" />
          <text x="${p.x}" y="${p.y + 4}" text-anchor="middle" font-size="11" font-weight="700" fill="#ffffff">${SafeSphere.escapeHtml(node.code)}</text>
          <text x="${p.x}" y="${p.y + 39}" text-anchor="middle" font-size="11" font-weight="600" fill="#1e293b">${SafeSphere.escapeHtml(node.name)}</text>
        </g>
      `;
    }).join('');

    svg.innerHTML = edgesMarkup + nodesMarkup;
  }

  function renderLinksTable() {
    const tbody = document.getElementById('linksTableBody');
    tbody.innerHTML = topology.links.map(link => {
      const isFailed = link.status === 'FAILED';
      const btn = canModify
        ? (isFailed
          ? `<button class="btn btn-outline-success btn-sm restore-link-btn" data-id="${link.id}">Restore</button>`
          : `<button class="btn btn-outline-danger btn-sm fail-link-btn" data-id="${link.id}">Simulate Fail</button>`)
        : '<span class="text-muted">View only</span>';
      return `
        <tr>
          <td class="fw-semibold">${SafeSphere.escapeHtml(link.sourceCode)} &harr; ${SafeSphere.escapeHtml(link.targetCode)}</td>
          <td>${link.cost}</td>
          <td>${link.latencyMs} ms</td>
          <td>${link.bandwidthMbps} Mbps</td>
          <td>${SafeSphere.statusBadge(link.status)}</td>
          <td class="text-end">${btn}</td>
        </tr>
      `;
    }).join('');

    document.querySelectorAll('.fail-link-btn').forEach(btn => {
      btn.addEventListener('click', () => handleLinkAction(btn.dataset.id, 'fail'));
    });
    document.querySelectorAll('.restore-link-btn').forEach(btn => {
      btn.addEventListener('click', () => handleLinkAction(btn.dataset.id, 'restore'));
    });
  }

  async function handleLinkAction(linkId, action) {
    if (!canModify) return;
    try {
      topology = await SafeSphere.apiFetch(`/api/network/links/${linkId}/${action}`, { method: 'POST' });
      renderTopologySvg();
      renderLinksTable();
      // Re-run Dijkstra automatically to demonstrate alternative route selection!
      await runDijkstra(true);
      await runDvr(true);
      SafeSphere.showAlert(
        'pageAlert',
        action === 'fail'
          ? 'Link failure simulated. Alternative route recalculated.'
          : 'Link restored. Routing updated.',
        action === 'fail' ? 'warning' : 'success'
      );
    } catch (err) {
      SafeSphere.showAlert('pageAlert', err.message, 'danger');
    }
  }

  function applyRouteHighlight(path) {
    highlightedEdges = new Set();
    for (let i = 0; i < path.length - 1; i++) {
      highlightedEdges.add(edgeKey(path[i], path[i + 1]));
    }
    renderTopologySvg();
  }

  function renderRouteBox(res) {
    const box = document.getElementById('routeSummaryText');
    if (!res.reachable) {
      box.innerHTML = `<span class="text-danger fw-semibold">${SafeSphere.escapeHtml(res.message || 'Destination unreachable due to failed links.')}</span>`;
      return;
    }
    const altTag = res.alternativeUsed
      ? '<span class="badge bg-warning text-dark ms-1">Alternative Route Active</span>'
      : '<span class="badge bg-success ms-1">Primary Shortest Path</span>';
    box.innerHTML = `
      <div class="mb-1"><strong>Path:</strong> ${res.path.map(SafeSphere.escapeHtml).join(' &rarr; ')} ${altTag}</div>
      <div><strong>Total Path Cost:</strong> ${res.totalCost} | <strong>Estimated Latency:</strong> ${res.estimatedLatencyMs} ms</div>
      <div class="text-muted mt-1">${SafeSphere.escapeHtml(res.message || '')}</div>
      ${incidentId && canModify ? '<button class="btn btn-success btn-sm mt-3" id="confirmIncidentResolutionBtn"><i class="bi bi-check2-circle me-1"></i>Confirm route and resolve incident</button>' : ''}
    `;
    document.getElementById('confirmIncidentResolutionBtn')?.addEventListener('click', async (event) => {
      const button = event.currentTarget;
      button.disabled = true;
      try {
        await SafeSphere.apiFetch(`/api/incidents/${encodeURIComponent(incidentId)}/resolve`, {
          method: 'POST',
          body: JSON.stringify({ sourceCode: res.sourceCode, destinationCode: res.destinationCode })
        });
        SafeSphere.showAlert('pageAlert', 'Route verified and incident marked resolved.', 'success');
        button.remove();
      } catch (err) {
        button.disabled = false;
        SafeSphere.showAlert('pageAlert', err.message, 'danger');
      }
    });
  }

  function renderRoutingTable(dvr) {
    document.getElementById('routingTableSubtitle').textContent =
      `Distance Vector Routing Table for Source Node: ${dvr.sourceCode} (Converged in ${dvr.iterations} iterations)`;
    const tbody = document.getElementById('routingTableBody');
    const entries = dvr.entries || [];
    if (!entries.length) {
      tbody.innerHTML = '<tr><td colspan="5" class="text-center text-muted py-3">No routing entries available.</td></tr>';
      return;
    }
    tbody.innerHTML = entries.map(row => `
      <tr>
        <td class="fw-semibold">${SafeSphere.escapeHtml(row.destinationName)} (${SafeSphere.escapeHtml(row.destinationCode)})</td>
        <td>${row.reachable ? SafeSphere.escapeHtml(row.nextHopCode) : '-'}</td>
        <td>${row.reachable ? row.cost : '∞'}</td>
        <td>${row.reachable ? row.path.map(SafeSphere.escapeHtml).join(' &rarr; ') : 'Unreachable'}</td>
        <td>${row.reachable ? '<span class="status-badge status-normal">Reachable</span>' : '<span class="status-badge status-critical">Unreachable</span>'}</td>
      </tr>
    `).join('');
  }

  function renderTrafficResult(res) {
    const el = document.getElementById('trafficSimSummary');
    el.innerHTML = `
      <div class="mb-1"><strong>Traffic Level:</strong> ${SafeSphere.statusBadge(res.trafficLevel)} | <strong>Route:</strong> ${SafeSphere.escapeHtml(res.routeSummary)}</div>
      <div><strong>Packets Sent / Received:</strong> ${res.packetsSent} / ${res.packetsReceived}</div>
      <div><strong>Packet Loss:</strong> ${res.packetLossPercent.toFixed(2)}% | <strong>PDR:</strong> ${res.packetDeliveryRatio.toFixed(2)}%</div>
      <div><strong>Throughput:</strong> ${res.throughputMbps.toFixed(2)} Mbps | <strong>End-to-End Delay:</strong> ${res.endToEndDelayMs.toFixed(2)} ms</div>
    `;
  }

  async function runDijkstra(silent = false) {
    if (!canModify) return;
    const sourceCode = document.getElementById('sourceNodeSelect').value;
    const destinationCode = document.getElementById('destNodeSelect').value;
    try {
      const res = await SafeSphere.apiFetch('/api/routing/dijkstra', {
        method: 'POST',
        body: JSON.stringify({ sourceCode, destinationCode })
      });
      applyRouteHighlight(res.path || []);
      renderRouteBox(res);
      if (!silent) SafeSphere.showAlert('pageAlert', 'Dijkstra shortest path computed and saved.', 'success');
    } catch (err) {
      SafeSphere.showAlert('pageAlert', err.message, 'danger');
    }
  }

  async function runDvr(silent = false) {
    if (!canModify) return;
    const sourceCode = document.getElementById('sourceNodeSelect').value;
    try {
      const res = await SafeSphere.apiFetch('/api/routing/dvr', {
        method: 'POST',
        body: JSON.stringify({ sourceCode })
      });
      renderRoutingTable(res);
      if (!silent) SafeSphere.showAlert('pageAlert', 'Distance Vector Routing table updated.', 'success');
    } catch (err) {
      SafeSphere.showAlert('pageAlert', err.message, 'danger');
    }
  }

  document.getElementById('runDijkstraBtn').addEventListener('click', () => runDijkstra(false));
  document.getElementById('runDvrBtn').addEventListener('click', () => runDvr(false));

  document.getElementById('restoreAllLinksBtn').addEventListener('click', async () => {
    if (!canModify) return;
    try {
      topology = await SafeSphere.apiFetch('/api/network/links/restore-all', { method: 'POST' });
      renderTopologySvg();
      renderLinksTable();
      await runDijkstra(true);
      await runDvr(true);
      SafeSphere.showAlert('pageAlert', 'All communication links restored.', 'success');
    } catch (err) {
      SafeSphere.showAlert('pageAlert', err.message, 'danger');
    }
  });

  document.getElementById('runTrafficSimBtn').addEventListener('click', async () => {
    if (!canModify) return;
    const trafficLevel = document.getElementById('trafficLevelSelect').value;
    const sourceCode = document.getElementById('sourceNodeSelect').value;
    const destinationCode = document.getElementById('destNodeSelect').value;
    try {
      const res = await SafeSphere.apiFetch('/api/simulations/traffic', {
        method: 'POST',
        body: JSON.stringify({ trafficLevel, sourceCode, destinationCode })
      });
      renderTrafficResult(res);
      if (res.path) applyRouteHighlight(res.path);
      SafeSphere.showAlert('pageAlert', `${trafficLevel} traffic simulation completed and saved to performance history.`, 'success');
    } catch (err) {
      SafeSphere.showAlert('pageAlert', err.message, 'danger');
    }
  });

  await loadTopology();
  await loadLatestSnapshot();
  if (incidentId && incidentDestination && canModify) await runDijkstra(true);
});
