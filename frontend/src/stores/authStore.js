import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import axios from 'axios'
import { setApiCredentials, clearApiCredentials } from '@/api/client'

const STORAGE_KEY = 'cos_auth'

export const useAuthStore = defineStore('auth', () => {
  const username = ref('')
  const password = ref('')
  const loading = ref(false)
  const error = ref(null)

  const isAuthenticated = computed(() => !!username.value && !!password.value)

  function restoreSession() {
    try {
      const raw = sessionStorage.getItem(STORAGE_KEY)
      if (!raw) return false
      const { username: u, password: p } = JSON.parse(raw)
      if (!u || !p) return false
      username.value = u
      password.value = p
      setApiCredentials(u, p)
      return true
    } catch {
      return false
    }
  }

  async function login(user, pass) {
    loading.value = true
    error.value = null
    const baseURL = import.meta.env.VITE_API_BASE_URL || ''

    try {
      await axios.get(`${baseURL}/api/health`, {
        auth: { username: user, password: pass }
      })

      username.value = user
      password.value = pass
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify({ username: user, password: pass }))
      setApiCredentials(user, pass)
      return true
    } catch (e) {
      if (e.response?.status === 401) {
        error.value = 'Invalid username or password'
      } else {
        error.value = 'Cannot reach backend — is it running on port 8080?'
      }
      return false
    } finally {
      loading.value = false
    }
  }

  function logout() {
    username.value = ''
    password.value = ''
    error.value = null
    sessionStorage.removeItem(STORAGE_KEY)
    clearApiCredentials()
  }

  return {
    username, password, loading, error, isAuthenticated,
    restoreSession, login, logout
  }
})
