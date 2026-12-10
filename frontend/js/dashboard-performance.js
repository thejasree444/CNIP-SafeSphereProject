// Dashboard 4: Performance Analysis with Chart.js

document.addEventListener('DOMContentLoaded', async () => {
  const user = await SafeSphere.initDashboardShell('performance', 'Performance Analysis');
  if (!user) return;

  const canModify = user.role === 'ADMINISTRATOR' || user.role === 'OPERATOR';
  let throughputDelayChart = null;
  let pdrLossChart = null;

  async function loadPerformance() {
    try {
      const data = await SafeSphere.apiFetch('/api/performance/summary');
      const tiers = data.trafficComparisons || [];
      const history = data.simulationHistory || [];

      updateKpis(tiers);
      renderComparisonTable(tiers);
      renderCharts(tiers);
      renderHistoryTable(history);
    } catch (err) {
      SafeSphere.showAlert('pageAlert', `Failed to load performance report: ${err.message}`, 'danger');
    }
  }

  function updateKpis(tiers) {
    if (!tiers.length) return;
    const totalSent = tiers.reduce((acc, t) => acc + (t.packetsSent || 0), 0);
    const totalRecv = tiers.reduce((acc, t) => acc + (t.packetsReceived || 0), 0);
    const avgLoss = tiers.reduce((acc, t) => acc + (t.packetLossPercent || 0), 0) / tiers.length;
    const avgPdr = tiers.reduce((acc, t) => acc + (t.packetDeliveryRatio || 0), 0) / tiers.length;
    const avgThroughput = tiers.reduce((acc, t) => acc + (t.throughputMbps || 0), 0) / tiers.length;
    const avgDelay = tiers.reduce((acc, t) => acc + (t.endToEndDelayMs || 0), 0) / tiers.length;

    document.getElementById('kpiPacketLoss').textContent = `${avgLoss.toFixed(2)}%`;
    document.getElementById('kpiThroughput').textContent = `${avgThroughput.toFixed(2)} Mbps`;
    document.getElementById('kpiDelay').textContent = `${avgDelay.toFixed(1)} ms`;
    document.getElementById('kpiPdr').textContent = `${avgPdr.toFixed(2)}%`;
    document.getElementById('kpiPacketsSent').textContent = totalSent.toLocaleString();
    document.getElementById('kpiPacketsRecv').textContent = totalRecv.toLocaleString();
  }

  function renderComparisonTable(tiers) {
    const tbody = document.getElementById('trafficComparisonBody');
    if (!tiers.length) {
      tbody.innerHTML = '<tr><td colspan="8" class="text-center text-muted py-3">No traffic simulation results recorded yet.</td></tr>';
      return;
    }
    tbody.innerHTML = tiers.map(t => `
      <tr>
        <td>${SafeSphere.statusBadge(t.trafficLevel)}</td>
        <td>${SafeSphere.escapeHtml(t.routeSummary || '-')}</td>
        <td>${t.packetsSent}</td>
        <td class="text-success fw-semibold">${t.packetsReceived}</td>
        <td class="text-danger fw-semibold">${t.packetLossPercent.toFixed(2)}%</td>
        <td class="text-success fw-semibold">${t.packetDeliveryRatio.toFixed(2)}%</td>
        <td>${t.throughputMbps.toFixed(2)}</td>
        <td>${t.endToEndDelayMs.toFixed(2)}</td>
      </tr>
    `).join('');
  }

  function renderCharts(tiers) {
    const order = ['LOW', 'MEDIUM', 'HIGH'];
    const byLevel = {};
    tiers.forEach(t => { byLevel[t.trafficLevel] = t; });

    const labels = order.map(lvl => `${lvl.charAt(0) + lvl.slice(1).toLowerCase()} Traffic`);
    const throughputs = order.map(lvl => byLevel[lvl]?.throughputMbps ?? 0);
    const delays = order.map(lvl => byLevel[lvl]?.endToEndDelayMs ?? 0);
    const pdrs = order.map(lvl => byLevel[lvl]?.packetDeliveryRatio ?? 0);
    const losses = order.map(lvl => byLevel[lvl]?.packetLossPercent ?? 0);

    const ctx1 = document.getElementById('throughputDelayChart').getContext('2d');
    if (throughputDelayChart) throughputDelayChart.destroy();
    throughputDelayChart = new Chart(ctx1, {
      type: 'bar',
      data: {
        labels,
        datasets: [
          {
            label: 'Throughput (Mbps)',
            data: throughputs,
            backgroundColor: 'rgba(6, 182, 212, 0.8)',
            borderColor: '#0891b2',
            borderWidth: 1
          },
          {
            label: 'End-to-End Delay (ms)',
            data: delays,
            backgroundColor: 'rgba(217, 119, 6, 0.78)',
            borderColor: '#d97706',
            borderWidth: 1
          }
        ]
      },
      options: {
        responsive: true,
        scales: { y: { beginAtZero: true } }
      }
    });

    const ctx2 = document.getElementById('pdrLossChart').getContext('2d');
    if (pdrLossChart) pdrLossChart.destroy();
    pdrLossChart = new Chart(ctx2, {
      type: 'bar',
      data: {
        labels,
        datasets: [
          {
            label: 'Packet Delivery Ratio (%)',
            data: pdrs,
            backgroundColor: 'rgba(22, 163, 74, 0.8)',
            borderColor: '#16a34a',
            borderWidth: 1
          },
          {
            label: 'Packet Loss (%)',
            data: losses,
            backgroundColor: 'rgba(220, 38, 38, 0.8)',
            borderColor: '#dc2626',
            borderWidth: 1
          }
        ]
      },
      options: {
        responsive: true,
        scales: { y: { beginAtZero: true, max: 100 } }
      }
    });
  }

  function renderHistoryTable(history) {
    const tbody = document.getElementById('simHistoryBody');
    if (!history.length) {
      tbody.innerHTML = '<tr><td colspan="5" class="text-center text-muted py-3">No simulations stored yet.</td></tr>';
      return;
    }
    tbody.innerHTML = history.map(item => `
      <tr>
        <td class="text-nowrap">${SafeSphere.escapeHtml(SafeSphere.formatDateTime(item.createdAt))}</td>
        <td><span class="badge bg-navy">${SafeSphere.escapeHtml(item.simulationType)}</span></td>
        <td>${SafeSphere.escapeHtml(item.executedBy)}</td>
        <td>${SafeSphere.escapeHtml(item.inputSummary)}</td>
        <td>${SafeSphere.escapeHtml(item.resultSummary)}</td>
      </tr>
    `).join('');
  }

  document.getElementById('refreshPerfBtn').addEventListener('click', loadPerformance);

  document.getElementById('runBenchmarkBtn').addEventListener('click', async () => {
    if (!canModify) return;
    const btn = document.getElementById('runBenchmarkBtn');
    btn.disabled = true;
    btn.innerHTML = '<span class="spinner-border spinner-border-sm me-1"></span>Running...';
    try {
      await SafeSphere.apiFetch('/api/performance/benchmark', { method: 'POST' });
      await loadPerformance();
      SafeSphere.showAlert('pageAlert', 'Low, Medium, and High traffic simulations completed and updated.', 'success');
    } catch (err) {
      SafeSphere.showAlert('pageAlert', err.message, 'danger');
    } finally {
      btn.disabled = false;
      btn.innerHTML = '<i class="bi bi-speedometer me-1"></i>Re-Run Low / Med / High Benchmark';
    }
  });

  await loadPerformance();
});
