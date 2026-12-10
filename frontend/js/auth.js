// Login and Registration handlers

document.addEventListener('DOMContentLoaded', () => {
  SafeSphere.initPasswordToggles();

  const loginForm = document.getElementById('loginForm');
  if (loginForm) {
    // If already logged in, go directly to Main Dashboard
    SafeSphere.apiFetch('/api/auth/me')
      .then(() => {
        window.location.href = '/dashboard-main.html';
      })
      .catch(() => {});

    loginForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      const btn = document.getElementById('loginSubmitBtn');
      const email = document.getElementById('email').value.trim();
      const password = document.getElementById('password').value;

      btn.disabled = true;
      btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>Signing In...';

      try {
        const signedIn = await SafeSphere.apiFetch('/api/auth/login', {
          method: 'POST',
          body: JSON.stringify({ email, password })
        });
        window.location.href = signedIn.role === 'VIEWER' ? '/dashboard-citizen.html' : '/dashboard-main.html';
      } catch (err) {
        SafeSphere.showAlert('authAlert', err.message || 'Invalid email or password.', 'danger');
        btn.disabled = false;
        btn.innerHTML = '<i class="bi bi-box-arrow-in-right me-1"></i>Sign In';
      }
    });
  }

  const registerForm = document.getElementById('registerForm');
  if (registerForm) {
    registerForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      const fullName = document.getElementById('fullName').value.trim();
      const email = document.getElementById('email').value.trim();
      const phone = document.getElementById('phone').value.trim();
      const password = document.getElementById('password').value;
      const confirmPassword = document.getElementById('confirmPassword').value;
      const role = document.getElementById('role').value;

      if (password !== confirmPassword) {
        SafeSphere.showAlert('authAlert', 'Password and Confirm Password do not match.', 'warning');
        return;
      }

      if (!['ADMINISTRATOR', 'OPERATOR', 'VIEWER'].includes(role)) {
        SafeSphere.showAlert('authAlert', 'Please select Administrator, Operator, or User.', 'warning');
        return;
      }

      const btn = document.getElementById('registerSubmitBtn');
      btn.disabled = true;
      btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>Creating Account...';

      try {
        await SafeSphere.apiFetch('/api/auth/register', {
          method: 'POST',
          body: JSON.stringify({ fullName, email, phone, password, confirmPassword, role })
        });
        SafeSphere.showAlert(
          'authAlert',
          'Registration successful! Redirecting you to the login page...',
          'success'
        );
        setTimeout(() => {
          window.location.href = '/login.html';
        }, 1200);
      } catch (err) {
        SafeSphere.showAlert('authAlert', err.message || 'Registration failed.', 'danger');
        btn.disabled = false;
        btn.innerHTML = '<i class="bi bi-person-plus me-1"></i>Create Account';
      }
    });
  }
});
