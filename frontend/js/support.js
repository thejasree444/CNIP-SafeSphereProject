document.addEventListener('DOMContentLoaded', () => {
  const form = document.getElementById('supportForm');
  if (!form) return;

  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    const button = document.getElementById('supportSubmitBtn');
    const alert = document.getElementById('supportAlert');
    button.disabled = true;
    button.innerHTML = '<span class="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>Sending...';
    alert.replaceChildren();

    try {
      const response = await fetch('/api/support', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          fullName: document.getElementById('supportName').value.trim(),
          email: document.getElementById('supportEmail').value.trim(),
          message: document.getElementById('supportMessage').value.trim()
        })
      });
      const result = await response.json();
      if (!response.ok) throw new Error(result.message || 'Could not send your question.');

      const notice = document.createElement('div');
      notice.className = 'alert alert-success py-2';
      notice.setAttribute('role', 'status');
      notice.textContent = result.message;
      alert.append(notice);
      form.reset();
    } catch (error) {
      const notice = document.createElement('div');
      notice.className = 'alert alert-danger py-2';
      notice.setAttribute('role', 'alert');
      notice.textContent = error.message || 'Could not send your question.';
      alert.append(notice);
    } finally {
      button.disabled = false;
      button.innerHTML = '<i class="bi bi-send me-2"></i>Send question';
    }
  });
});
