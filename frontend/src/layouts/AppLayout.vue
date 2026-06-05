<template>
  <div class="app-shell">
    <aside class="sidebar">
      <div class="brand">
        <i class="ti ti-brain"></i>
        <div>
          <div class="brand-title">Chief of Staff</div>
          <div class="brand-sub">Stardust Telecom</div>
        </div>
      </div>

      <nav class="nav">
        <RouterLink to="/action-center" class="nav-link">
          <i class="ti ti-layout-dashboard"></i> Action Center
        </RouterLink>
        <RouterLink to="/inbox" class="nav-link">
          <i class="ti ti-inbox"></i> Inbox
          <span v-if="store.pendingCount" class="badge">{{ store.pendingCount }}</span>
        </RouterLink>
        <RouterLink to="/tasks" class="nav-link">
          <i class="ti ti-checklist"></i> Tasks
        </RouterLink>
        <RouterLink to="/outbox" class="nav-link">
          <i class="ti ti-send"></i> Outbox
        </RouterLink>
        <RouterLink to="/contacts" class="nav-link">
          <i class="ti ti-address-book"></i> Contacts
        </RouterLink>
        <RouterLink to="/notes" class="nav-link">
          <i class="ti ti-notebook"></i> Notes
        </RouterLink>
        <RouterLink to="/calendar" class="nav-link">
          <i class="ti ti-calendar"></i> Calendar
        </RouterLink>
        <RouterLink to="/analytics" class="nav-link">
          <i class="ti ti-chart-bar"></i> Analytics
        </RouterLink>
        <RouterLink to="/audit" class="nav-link">
          <i class="ti ti-history"></i> Audit Log
        </RouterLink>
        <RouterLink to="/batch" class="nav-link">
          <i class="ti ti-stack-2"></i> Batch
        </RouterLink>
        <RouterLink to="/connections" class="nav-link">
          <i class="ti ti-plug-connected"></i> Connections
        </RouterLink>
        <RouterLink to="/profile" class="nav-link">
          <i class="ti ti-user-cog"></i> Profile
        </RouterLink>
      </nav>

      <div class="sidebar-footer">
        <div class="user-row">
          <i class="ti ti-user"></i>
          <span class="user-name">{{ auth.username }}</span>
        </div>
        <div class="footer-status">
          <div class="status-dot" :class="store.wsConnected ? 'online' : 'offline'"></div>
          <span>{{ store.wsConnected ? 'Live' : 'Offline' }}</span>
        </div>
        <button class="btn-logout" @click="handleLogout">
          <i class="ti ti-logout"></i> Sign out
        </button>
      </div>
    </aside>

    <main class="main">
      <header class="topbar">
        <h1>{{ route.meta.title }}</h1>
        <div class="topbar-actions">
          <GlobalSearch />
          <button type="button" class="btn-capture" @click="captureOpen = true">
            <i class="ti ti-bolt"></i> Capture
          </button>
          <span class="health-pill" :class="store.health.status === 'UP' ? 'ok' : 'err'">
            {{ store.health.status || '…' }}
          </span>
          <a :href="swaggerUrl" target="_blank" class="link-btn">
            <i class="ti ti-api"></i> Swagger
          </a>
        </div>
      </header>
      <section class="content">
        <RouterView />
      </section>
    </main>

    <QuickCapturePanel :open="captureOpen" @close="captureOpen = false" @created="onCaptured" />
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAssistantStore } from '@/stores/assistantStore'
import { useAuthStore } from '@/stores/authStore'
import { getSwaggerUrl } from '@/api/client'
import { initPushNotifications } from '@/services/pushNotifications'
import GlobalSearch from '@/components/GlobalSearch.vue'
import QuickCapturePanel from '@/components/QuickCapturePanel.vue'

const route = useRoute()
const router = useRouter()
const store = useAssistantStore()
const auth = useAuthStore()
const captureOpen = ref(false)

const swaggerUrl = computed(() => getSwaggerUrl())

onMounted(() => {
  store.bootstrap()
  initPushNotifications()
})

onUnmounted(() => {
  store.disconnectWebSocket()
})

function handleLogout() {
  store.disconnectWebSocket()
  auth.logout()
  router.push('/login')
}

function onCaptured(result) {
  store.loadTasks()
  if (result?.created?.includes('TASK')) router.push('/tasks')
  else if (result?.created?.includes('CALENDAR')) router.push('/calendar')
  else if (result?.created?.includes('NOTE')) router.push('/notes')
}
</script>

<style scoped>
.user-row {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  font-size: 0.8rem;
  margin-bottom: 0.5rem;
  opacity: 0.9;
}
.user-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.footer-status {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  font-size: 0.8rem;
  opacity: 0.7;
  margin-bottom: 0.75rem;
}
.btn-logout {
  width: 100%;
  padding: 0.45rem;
  background: rgba(255,255,255,0.08);
  border: 1px solid rgba(255,255,255,0.15);
  border-radius: 6px;
  color: #c7d2fe;
  font-size: 0.8rem;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0.35rem;
  font-family: inherit;
}
.btn-logout:hover { background: rgba(255,255,255,0.14); }
.btn-capture {
  background: #eef2ff;
  border: 1px solid #c7d2fe;
  color: #4338ca;
  padding: 0.35rem 0.7rem;
  font-size: 0.8rem;
}
.btn-capture:hover { background: #e0e7ff; }
</style>
