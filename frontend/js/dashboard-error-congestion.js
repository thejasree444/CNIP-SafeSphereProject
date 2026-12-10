// Dashboard 3: Error Recovery & Congestion Control

document.addEventListener('DOMContentLoaded', async () => {
  const user = await SafeSphere.initDashboardShell('error', 'Error Recovery & Congestion Control');
  if (!user) return;

  const canModify = user.role === 'ADMINISTRATOR' || user.role === 'OPERATOR';
  let lastTransmittedFrame = '';

  function renderCrcResult(res) {
    lastTransmittedFrame = res.transmittedFrame || '';
    if (!document.getElementById('crcReceivedBits').value.trim()) {
      document.getElementById('crcReceivedBits').value = lastTransmittedFrame;
    }

    const statusBadge = res.corrupted
      ? '<span class="status-badge status-critical">Corrupted Data Detected</span>'
      : '<span class="status-badge status-normal">No Error Detected (Valid)</span>';

    document.getElementById('crcSummaryBox').innerHTML = `
      <div class="d-flex justify-content-between align-items-center mb-1">
        <span><strong>CRC Remainder:</strong> <code class="fs-6">${SafeSphere.escapeHtml(res.remainder)}</code></span>
        ${statusBadge}
      </div>
      <div><strong>Transmitted Frame:</strong> <code>${SafeSphere.escapeHtml(res.transmittedFrame)}</code></div>
      <div><strong>Checked Frame:</strong> <code>${SafeSphere.escapeHtml(res.checkedFrame)}</code> (Check Remainder: <code>${SafeSphere.escapeHtml(res.checkRemainder)}</code>)</div>
    `;
    document.getElementById('crcLog').textContent = (res.steps || []).join('\n') || 'Completed.';
  }

  function renderGbnResult(res) {
    document.getElementById('gbnSummaryBox').innerHTML = `
      <div class="row g-2">
        <div class="col-6 col-sm-3"><strong>Frames:</strong> ${res.totalFrames}</div>
        <div class="col-6 col-sm-3"><strong>Window:</strong> ${res.windowSize}</div>
        <div class="col-6 col-sm-3"><strong>Transmissions:</strong> ${res.totalTransmissions}</div>
        <div class="col-6 col-sm-3"><strong>Retransmissions:</strong> <span class="text-danger fw-bold">${res.retransmissions}</span></div>
      </div>
      <div class="mt-1"><strong>Total ACKs Received:</strong> ${res.acknowledgements} | <strong>Efficiency:</strong> ${res.efficiencyPercent.toFixed(1)}%</div>
    `;
    document.getElementById('gbnLog').textContent = (res.events || []).join('\n') || 'Completed.';
  }

  function renderLeakyBucketResult(res) {
    document.getElementById('lbSummaryBox').innerHTML = `
      <div class="row g-2">
        <div class="col-6 col-md-3"><strong>Total Incoming:</strong> ${res.totalIncoming} pkts</div>
        <div class="col-6 col-md-3"><strong>Total Transmitted:</strong> <span class="text-success fw-bold">${res.totalTransmitted} pkts</span></div>
        <div class="col-6 col-md-3"><strong>Total Dropped:</strong> <span class="text-danger fw-bold">${res.totalDropped} pkts</span></div>
        <div class="col-6 col-md-3"><strong>Final Remaining:</strong> ${res.finalBucketLevel} / ${res.bucketCapacity}</div>
      </div>
    `;
    const tbody = document.getElementById('lbTableBody');
    const steps = res.steps || [];
    if (!steps.length) {
      tbody.innerHTML = '<tr><td colspan="6" class="text-center text-muted py-3">No steps recorded.</td></tr>';
      return;
    }
    tbody.innerHTML = steps.map(s => `
      <tr>
        <td class="fw-semibold">Tick ${s.timeSlot}</td>
        <td>${s.incoming}</td>
        <td>${s.bucketBeforeLeak}</td>
        <td>${s.dropped > 0 ? `<span class="text-danger fw-bold">${s.dropped}</span>` : '0'}</td>
        <td><span class="text-success fw-semibold">${s.transmitted}</span></td>
        <td>${s.remaining}</td>
      </tr>
    `).join('');
  }

  // Load latest saved outputs for review, including User accounts.
  try {
    const latest = await SafeSphere.apiFetch('/api/algorithms/latest');
    if (latest.crc) renderCrcResult(latest.crc);
    if (latest.goBackN) renderGbnResult(latest.goBackN);
    if (latest.leakyBucket) renderLeakyBucketResult(latest.leakyBucket);
  } catch (_) {}

  document.getElementById('corruptBitBtn').addEventListener('click', () => {
    const recvEl = document.getElementById('crcReceivedBits');
    let bits = recvEl.value.trim() || lastTransmittedFrame;
    if (!bits || !/^[01]+$/.test(bits)) {
      SafeSphere.showAlert('pageAlert', 'Calculate CRC first or enter valid binary bits to flip.', 'warning');
      return;
    }
    const idx = Math.floor(bits.length / 2);
    const flipped = bits[idx] === '0' ? '1' : '0';
    recvEl.value = bits.slice(0, idx) + flipped + bits.slice(idx + 1);
  });

  document.getElementById('crcForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!canModify) return;
    const dataBits = document.getElementById('crcDataBits').value.trim();
    const generatorBits = document.getElementById('crcGeneratorBits').value.trim();
    const receivedBits = document.getElementById('crcReceivedBits').value.trim();

    try {
      const res = await SafeSphere.apiFetch('/api/algorithms/crc', {
        method: 'POST',
        body: JSON.stringify({ dataBits, generatorBits, receivedBits })
      });
      renderCrcResult(res);
      SafeSphere.showAlert('pageAlert', 'CRC calculation completed.', 'success');
    } catch (err) {
      SafeSphere.showAlert('pageAlert', err.message, 'danger');
    }
  });

  document.getElementById('gbnForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!canModify) return;
    const totalFrames = Number(document.getElementById('gbnTotalFrames').value);
    const windowSize = Number(document.getElementById('gbnWindowSize').value);
    const lostFrame = Number(document.getElementById('gbnLostFrame').value);

    try {
      const res = await SafeSphere.apiFetch('/api/algorithms/go-back-n', {
        method: 'POST',
        body: JSON.stringify({ totalFrames, windowSize, lostFrame })
      });
      renderGbnResult(res);
      SafeSphere.showAlert('pageAlert', 'Go-Back-N simulation completed.', 'success');
    } catch (err) {
      SafeSphere.showAlert('pageAlert', err.message, 'danger');
    }
  });

  document.getElementById('leakyForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    if (!canModify) return;
    const bucketCapacity = Number(document.getElementById('lbCapacity').value);
    const outgoingRate = Number(document.getElementById('lbOutgoingRate').value);
    const incomingPackets = document.getElementById('lbIncomingRates').value
      .split(',')
      .map(s => Number(s.trim()))
      .filter(n => !Number.isNaN(n) && n >= 0);

    if (!incomingPackets.length) {
      SafeSphere.showAlert('pageAlert', 'Enter comma-separated incoming packet counts (e.g. 5, 9, 7, 3).', 'warning');
      return;
    }

    try {
      const res = await SafeSphere.apiFetch('/api/algorithms/leaky-bucket', {
        method: 'POST',
        body: JSON.stringify({ bucketCapacity, outgoingRate, incomingPackets })
      });
      renderLeakyBucketResult(res);
      SafeSphere.showAlert('pageAlert', 'Leaky Bucket simulation completed.', 'success');
    } catch (err) {
      SafeSphere.showAlert('pageAlert', err.message, 'danger');
    }
  });
});
