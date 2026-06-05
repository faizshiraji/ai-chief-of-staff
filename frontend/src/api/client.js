import axios from 'axios'

const baseURL = import.meta.env.VITE_API_BASE_URL || ''

const api = axios.create({ baseURL })

api.interceptors.request.use((config) => {
  const auth = config.auth || currentAuth
  if (auth?.username && auth?.password) {
    config.auth = auth
  }
  return config
})

api.interceptors.response.use(
  (res) => res,
  (error) => {
    if (error.response?.status === 401 && !error.config?.url?.includes('/api/health')) {
      sessionStorage.removeItem('cos_auth')
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    return Promise.reject(error)
  }
)

let currentAuth = null

export function setApiCredentials(username, password) {
  currentAuth = { username, password }
}

export function clearApiCredentials() {
  currentAuth = null
}

export function getApiCredentials() {
  return currentAuth
}

export default api

export function getApiBaseUrl() {
  return baseURL || window.location.origin
}

export function getSwaggerUrl() {
  return `${getApiBaseUrl()}/swagger-ui.html`
}
