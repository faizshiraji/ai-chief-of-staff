<template>
  <div class="jira-layout">
    <nav class="jira-subnav no-print" aria-label="Jira sections">
      <RouterLink
        v-for="tab in tabs"
        :key="tab.to"
        :to="tab.to"
        class="jira-subnav-link"
        :class="{ active: isActive(tab.to) }"
      >
        <i :class="`ti ${tab.icon}`"></i>
        {{ tab.label }}
      </RouterLink>
    </nav>
    <RouterView />
  </div>
</template>

<script setup>
import { useRoute } from 'vue-router'

const route = useRoute()

const tabs = [
  { to: '/jira/issues', icon: 'ti-list', label: 'Issues' },
  { to: '/jira/done', icon: 'ti-chart-bar', label: 'Done chart' },
  { to: '/jira/weekly', icon: 'ti-report-analytics', label: 'Weekly report' },
  { to: '/jira/person', icon: 'ti-user', label: 'Person projects' }
]

function isActive(path) {
  return route.path === path || route.path.startsWith(path + '/')
}
</script>

<style scoped>
.jira-layout {
  display: flex;
  flex-direction: column;
  gap: 1rem;
}
.jira-subnav {
  display: inline-flex;
  flex-wrap: wrap;
  gap: 0.35rem;
  padding: 0.3rem;
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: 10px;
  width: fit-content;
}
.jira-subnav-link {
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
  padding: 0.45rem 0.85rem;
  border-radius: 8px;
  color: var(--muted);
  text-decoration: none;
  font-size: 0.9rem;
  font-weight: 500;
}
.jira-subnav-link:hover {
  background: var(--surface, #fff);
  color: inherit;
  text-decoration: none;
}
.jira-subnav-link.active {
  background: var(--surface, #fff);
  color: inherit;
  font-weight: 700;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.06);
}
</style>
