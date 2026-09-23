<template>
  <div class="app-shell" :class="{ 'nav-open': mobileNavOpen }">
    <div class="sidebar-backdrop" aria-hidden="true" @click="closeNav" />

    <aside class="sidebar">
      <div class="brand">
        <i class="ti ti-brain"></i>
        <div>
          <div class="brand-title">Chief of Staff</div>
          <div class="brand-sub">Stardust Telecom</div>
        </div>
        <button type="button" class="sidebar-close mobile-only" aria-label="Close menu" @click="closeNav">
          <i class="ti ti-x"></i>
        </button>
      </div>

      <nav class="nav">
        <template v-for="item in navItems" :key="item.to">
          <RouterLink
            :to="item.to"
            class="nav-link"
            :class="{ active: isNavActive(item) }"
            @click="onNavClick(item, $event)"
          >
            <i :class="`ti ${item.icon}`"></i> {{ item.label }}
            <span v-if="item.badge?.()" class="badge">{{ item.badge() }}</span>
            <i v-if="item.children" class="ti ti-chevron-down nav-chevron" :class="{ open: isGroupOpen(item) }"></i>
          </RouterLink>
          <div v-if="item.children && isGroupOpen(item)" class="nav-children">
            <RouterLink
              v-for="child in item.children"
              :key="child.to"
              :to="child.to"
              class="nav-link nav-child"
              @click="closeNav"
            >
              <i :class="`ti ${child.icon}`"></i> {{ child.label }}
            </RouterLink>
          </div>
        </template>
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
        <button type="button" class="mobile-menu-btn mobile-only" aria-label="Open menu" @click="openNav">
          <i class="ti ti-menu-2"></i>
        </button>
        <h1>{{ route.meta.title }}</h1>
        <div class="topbar-actions">
          <GlobalSearch />
          <button type="button" class="btn-capture" @click="captureOpen = true" title="Quick capture">
            <i class="ti ti-bolt"></i>
            <span class="capture-label">Capture</span>
          </button>
          <span class="health-pill desktop-only" :class="store.health.status === 'UP' ? 'ok' : 'err'">
            {{ store.health.status || '…' }}
          </span>
          <a :href="swaggerUrl" target="_blank" class="link-btn desktop-only">
            <i class="ti ti-api"></i> Swagger
          </a>
        </div>
      </header>
      <section class="content">
        <RouterView />
      </section>
    </main>

    <nav class="bottom-nav mobile-only" aria-label="Main navigation">
      <RouterLink
        v-for="tab in bottomTabs"
        :key="tab.to"
        :to="tab.to"
        class="bottom-nav-link"
        :class="{ active: isActiveTab(tab.to) }"
      >
        <i :class="`ti ${tab.icon}`"></i>
        <span>{{ tab.label }}</span>
        <span v-if="tab.badge?.()" class="nav-badge">{{ tab.badge() }}</span>
      </RouterLink>
      <button type="button" class="bottom-nav-link" :class="{ active: mobileNavOpen }" @click="toggleNav">
        <i class="ti ti-dots"></i>
        <span>More</span>
      </button>
    </nav>

    <QuickCapturePanel :open="captureOpen" @close="captureOpen = false" @created="onCaptured" />
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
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
const mobileNavOpen = ref(false)

const swaggerUrl = computed(() => getSwaggerUrl())

const navItems = [
  { to: '/action-center', icon: 'ti-layout-dashboard', label: 'Action Center' },
  { to: '/inbox', icon: 'ti-inbox', label: 'Inbox', badge: () => store.pendingCount || null },
  { to: '/tasks', icon: 'ti-checklist', label: 'Tasks' },
  {
    to: '/jira/issues',
    icon: 'ti-brand-jira',
    label: 'Jira',
    children: [
      { to: '/jira/issues', icon: 'ti-list', label: 'Issues' },
      { to: '/jira/done', icon: 'ti-chart-bar', label: 'Done chart' },
      { to: '/jira/weekly', icon: 'ti-report-analytics', label: 'Weekly report' },
      { to: '/jira/person', icon: 'ti-user', label: 'Person projects' }
    ]
  },
  { to: '/outbox', icon: 'ti-send', label: 'Outbox' },
  { to: '/contacts', icon: 'ti-address-book', label: 'Contacts' },
  { to: '/notes', icon: 'ti-notebook', label: 'Notes' },
  { to: '/calendar', icon: 'ti-calendar', label: 'Calendar' },
  { to: '/analytics', icon: 'ti-chart-bar', label: 'Analytics' },
  { to: '/audit', icon: 'ti-history', label: 'Audit Log' },
  { to: '/batch', icon: 'ti-stack-2', label: 'Batch' },
  { to: '/register', icon: 'ti-clipboard-list', label: 'Register' },
  { to: '/connections', icon: 'ti-plug-connected', label: 'Connections' },
  { to: '/profile', icon: 'ti-user-cog', label: 'Profile' }
]

const bottomTabs = [
  { to: '/action-center', icon: 'ti-layout-dashboard', label: 'Home' },
  { to: '/inbox', icon: 'ti-inbox', label: 'Inbox', badge: () => store.pendingCount || null },
  { to: '/tasks', icon: 'ti-checklist', label: 'Tasks' },
  { to: '/calendar', icon: 'ti-calendar', label: 'Calendar' }
]

function isActiveTab(path) {
  return route.path === path || route.path.startsWith(path + '/')
}

function isNavActive(item) {
  if (item.children) return route.path.startsWith('/jira')
  return route.path === item.to || route.path.startsWith(item.to + '/')
}

function isGroupOpen(item) {
  return !!item.children && route.path.startsWith('/jira')
}

function onNavClick(item, event) {
  if (item.children) {
    // Parent goes to first child; keep sidebar open briefly handled by route watch
  }
  closeNav()
}

function openNav() {
  mobileNavOpen.value = true
  document.body.style.overflow = 'hidden'
}

function closeNav() {
  mobileNavOpen.value = false
  document.body.style.overflow = ''
}

function toggleNav() {
  if (mobileNavOpen.value) closeNav()
  else openNav()
}

watch(() => route.path, closeNav)

onMounted(() => {
  store.bootstrap()
  initPushNotifications()
})

onUnmounted(() => {
  store.disconnectWebSocket()
  document.body.style.overflow = ''
})

function handleLogout() {
  closeNav()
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
.brand {
  position: relative;
  display: flex;
  align-items: center;
  gap: 0.75rem;
}

.sidebar-close {
  display: none;
  margin-left: auto;
  width: 2.25rem;
  height: 2.25rem;
  border: none;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.1);
  color: #e0e7ff;
  font-size: 1.1rem;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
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
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
}
.btn-capture:hover { background: #e0e7ff; }
</style>
