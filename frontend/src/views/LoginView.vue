<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-brand">
        <i class="ti ti-brain"></i>
        <div>
          <h1>AI Chief of Staff</h1>
          <p>Stardust Telecom</p>
        </div>
      </div>

      <form class="login-form" @submit.prevent="handleSubmit">
        <label>
          <span>Username</span>
          <input
            v-model="form.username"
            type="text"
            autocomplete="username"
            placeholder="admin"
            required
            :disabled="auth.loading"
          />
        </label>

        <label>
          <span>Password</span>
          <input
            v-model="form.password"
            type="password"
            autocomplete="current-password"
            placeholder="••••••••"
            required
            :disabled="auth.loading"
          />
        </label>

        <p v-if="auth.error" class="error-msg">
          <i class="ti ti-alert-circle"></i> {{ auth.error }}
        </p>

        <button type="submit" class="btn-login" :disabled="auth.loading">
          <i v-if="auth.loading" class="ti ti-loader spin"></i>
          <i v-else class="ti ti-login"></i>
          {{ auth.loading ? 'Signing in…' : 'Sign in' }}
        </button>
      </form>

      <p class="login-footer">
        Uses the same credentials as the backend API (Spring Security).
      </p>
    </div>
  </div>
</template>

<script setup>
import { reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/authStore'
import { useAssistantStore } from '@/stores/assistantStore'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const assistant = useAssistantStore()

const form = reactive({
  username: '',
  password: ''
})

async function handleSubmit() {
  const ok = await auth.login(form.username, form.password)
  if (ok) {
    await assistant.bootstrap()
    const redirect = route.query.redirect || '/inbox'
    router.push(redirect)
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #1e1b4b 0%, #312e81 50%, #4f46e5 100%);
  padding: 1.5rem;
}

.login-card {
  width: 100%;
  max-width: 400px;
  background: #fff;
  border-radius: 16px;
  padding: 2rem;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.25);
}

.login-brand {
  display: flex;
  align-items: center;
  gap: 1rem;
  margin-bottom: 2rem;
}
.login-brand i {
  font-size: 2.5rem;
  color: #4f46e5;
}
.login-brand h1 {
  margin: 0;
  font-size: 1.25rem;
  color: #111827;
}
.login-brand p {
  margin: 0.15rem 0 0;
  font-size: 0.85rem;
  color: #6b7280;
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}
.login-form label {
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
}
.login-form label span {
  font-size: 0.8rem;
  font-weight: 600;
  color: #374151;
}
.login-form input {
  padding: 0.65rem 0.85rem;
  border: 1px solid #d1d5db;
  border-radius: 8px;
  font-size: 0.95rem;
  font-family: inherit;
  transition: border-color 0.15s, box-shadow 0.15s;
}
.login-form input:focus {
  outline: none;
  border-color: #4f46e5;
  box-shadow: 0 0 0 3px rgba(79, 70, 229, 0.15);
}
.login-form input:disabled {
  background: #f9fafb;
  opacity: 0.7;
}

.error-msg {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  margin: 0;
  padding: 0.65rem 0.85rem;
  background: #fef2f2;
  color: #991b1b;
  border-radius: 8px;
  font-size: 0.85rem;
}

.btn-login {
  margin-top: 0.5rem;
  padding: 0.75rem;
  background: #4f46e5;
  color: #fff;
  border: none;
  border-radius: 8px;
  font-size: 0.95rem;
  font-weight: 600;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.5rem;
  font-family: inherit;
  transition: background 0.15s;
}
.btn-login:hover:not(:disabled) { background: #4338ca; }
.btn-login:disabled { opacity: 0.7; cursor: not-allowed; }

.spin { animation: spin 0.8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }

.login-footer {
  margin: 1.5rem 0 0;
  text-align: center;
  font-size: 0.78rem;
  color: #9ca3af;
}
</style>
