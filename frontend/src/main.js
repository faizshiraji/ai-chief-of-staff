import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import { useAuthStore } from '@/stores/authStore'
import './assets/main.css'
import './assets/mobile.css'

const app = createApp(App)
const pinia = createPinia()
app.use(pinia)

useAuthStore().restoreSession()

app.use(router)
app.mount('#app')
