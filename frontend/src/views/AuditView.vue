<template>
  <div class="audit-view">
    <div class="toolbar">
      <p class="intro">Timeline of AI decisions, approvals, sends, reminders, and system events.</p>
      <div class="filters">
        <select v-model="typeFilter" @change="load">
          <option value="">All events</option>
          <option value="AI_ANALYZED">AI analyzed</option>
          <option value="TASK_APPROVED">Task approved</option>
          <option value="TASK_DISMISSED">Task dismissed</option>
          <option value="DELEGATION_SENT">Delegation sent</option>
          <option value="DRAFT_SENT">Draft sent</option>
          <option value="REMINDER_FIRED">Reminder</option>
          <option value="COST_ALERT">Cost alert</option>
          <option value="EXCHANGE_STALE">Exchange stale</option>
        </select>
        <button class="btn-refresh" :disabled="loading" @click="load">
          <i class="ti ti-refresh"></i> Refresh
        </button>
      </div>
    </div>

    <div v-if="loading" class="loading">Loading audit log…</div>

    <div v-else class="timeline">
      <div v-for="e in events" :key="e.id" class="event-row">
        <div class="event-time">{{ formatTime(e.createdAt) }}</div>
        <div class="event-body">
          <span class="event-type">{{ e.eventType }}</span>
          <span class="event-actor">{{ e.actor }}</span>
          <div class="event-summary">{{ e.summary }}</div>
          <div v-if="e.detail" class="event-detail">{{ e.detail }}</div>
          <div v-if="e.entityType" class="event-meta">{{ e.entityType }} #{{ e.entityId }}</div>
        </div>
      </div>
      <div v-if="events.length === 0" class="empty">No audit events yet.</div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '@/api/client'
import { formatDateTime } from '@/utils/datetime'

const loading = ref(false)
const events = ref([])
const typeFilter = ref('')

onMounted(load)

async function load() {
  loading.value = true
  try {
    const params = { limit: 200 }
    if (typeFilter.value) params.type = typeFilter.value
    const res = await api.get('/api/audit', { params })
    events.value = res.data
  } finally {
    loading.value = false
  }
}

function formatTime(iso) {
  return formatDateTime(iso) || ''
}
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 1rem; margin-bottom: 1rem; flex-wrap: wrap; }
.intro { margin: 0; color: var(--muted); flex: 1; }
.filters { display: flex; gap: 0.5rem; align-items: center; }
.filters select {
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.45rem 0.65rem;
  font-family: inherit;
}
.timeline { display: flex; flex-direction: column; gap: 0.5rem; }
.event-row {
  display: grid;
  grid-template-columns: 160px 1fr;
  gap: 1rem;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.75rem 1rem;
}
.event-time { font-size: 0.75rem; color: var(--muted); }
.event-type {
  font-size: 0.7rem;
  font-weight: 700;
  text-transform: uppercase;
  color: #4338ca;
  margin-right: 0.5rem;
}
.event-actor { font-size: 0.7rem; color: var(--muted); }
.event-summary { font-weight: 600; font-size: 0.9rem; margin-top: 0.2rem; }
.event-detail, .event-meta { font-size: 0.8rem; color: var(--muted); margin-top: 0.2rem; }
.empty, .loading { color: var(--muted); }
@media (max-width: 700px) {
  .event-row { grid-template-columns: 1fr; }
}
</style>
