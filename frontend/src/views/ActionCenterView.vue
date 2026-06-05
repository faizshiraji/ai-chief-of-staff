<template>
  <div class="action-center">
    <div class="toolbar">
      <p class="intro">
        Your daily command view — decisions, follow-ups, reminders, and this week's meetings in one place.
      </p>
      <button class="btn-refresh" :disabled="loading" @click="load">
        <i class="ti ti-refresh"></i> Refresh
      </button>
    </div>

    <div v-if="loading" class="loading">Loading action center…</div>

    <div v-else class="grid">
      <section class="panel decision">
        <div class="panel-head">
          <h2><i class="ti ti-gavel"></i> Needs decision today</h2>
          <span class="count-pill">{{ data.counts?.needsDecisionToday || 0 }}</span>
        </div>
        <div class="item-list">
          <button
            v-for="item in data.needsDecisionToday"
            :key="`${item.type}-${item.id}`"
            class="item-card"
            @click="go(item)"
          >
            <div class="item-top">
              <span class="type-tag">{{ typeLabel(item.type) }}</span>
              <span v-if="item.urgency" class="urgency-tag" :class="`u-${item.urgency.toLowerCase()}`">
                {{ item.urgency }}
              </span>
            </div>
            <div class="item-title">{{ item.title }}</div>
            <div v-if="item.subtitle" class="item-sub">{{ item.subtitle }}</div>
          </button>
          <div v-if="!data.needsDecisionToday?.length" class="empty">Nothing needs your decision right now.</div>
        </div>
      </section>

      <section class="panel waiting">
        <div class="panel-head">
          <h2><i class="ti ti-hourglass"></i> Waiting on others</h2>
          <span class="count-pill">{{ data.counts?.waitingOnOthers || 0 }}</span>
        </div>
        <div class="item-list">
          <button
            v-for="item in data.waitingOnOthers"
            :key="`wait-${item.id}`"
            class="item-card"
            @click="go(item)"
          >
            <div class="item-top">
              <span class="type-tag">Delegated</span>
              <span class="status-tag">{{ item.status }}</span>
            </div>
            <div class="item-title">{{ item.title }}</div>
            <div v-if="item.subtitle" class="item-sub">{{ item.subtitle }}</div>
          </button>
          <div v-if="!data.waitingOnOthers?.length" class="empty">No open delegations waiting.</div>
        </div>
      </section>

      <section class="panel reminders">
        <div class="panel-head">
          <h2><i class="ti ti-bell"></i> Due reminders</h2>
          <span class="count-pill warn">{{ data.counts?.dueReminders || 0 }}</span>
        </div>
        <div class="item-list">
          <button
            v-for="item in data.dueReminders"
            :key="`rem-${item.id}`"
            class="item-card"
            @click="go(item)"
          >
            <div class="item-top">
              <span class="type-tag">Reminder</span>
              <span class="time-tag">{{ formatTime(item.timestamp) }}</span>
            </div>
            <div class="item-title">{{ item.title }}</div>
            <div v-if="item.subtitle" class="item-sub">{{ item.subtitle }}</div>
          </button>
          <div v-if="!data.dueReminders?.length" class="empty">No overdue reminders.</div>
        </div>
      </section>

      <section class="panel meetings">
        <div class="panel-head">
          <h2><i class="ti ti-calendar-event"></i> This week's meetings</h2>
          <span class="count-pill">{{ data.counts?.weekMeetings || 0 }}</span>
        </div>
        <div class="item-list">
          <button
            v-for="item in data.weekMeetings"
            :key="`cal-${item.id}`"
            class="item-card"
            @click="go(item)"
          >
            <div class="item-top">
              <span class="type-tag">Meeting</span>
              <span class="time-tag">{{ formatTime(item.timestamp) }}</span>
            </div>
            <div class="item-title">{{ item.title }}</div>
            <div v-if="item.subtitle" class="item-sub">{{ item.subtitle }}</div>
          </button>
          <div v-if="!data.weekMeetings?.length" class="empty">No meetings scheduled this week.</div>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import api from '@/api/client'

const router = useRouter()
const loading = ref(false)
const data = reactive({
  needsDecisionToday: [],
  waitingOnOthers: [],
  dueReminders: [],
  weekMeetings: [],
  counts: {}
})

onMounted(load)

async function load() {
  loading.value = true
  try {
    const res = await api.get('/api/action-center')
    Object.assign(data, res.data)
  } finally {
    loading.value = false
  }
}

function go(item) {
  if (item.route) router.push(item.route)
}

function typeLabel(type) {
  const map = {
    TASK: 'Task',
    MESSAGE_EMAIL: 'Email',
    MESSAGE_WHATSAPP: 'WhatsApp',
    CALENDAR: 'Calendar',
    REMINDER: 'Reminder'
  }
  return map[type] || type
}

function formatTime(iso) {
  if (!iso) return ''
  return new Date(iso).toLocaleString(undefined, {
    month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
  })
}
</script>

<style scoped>
.action-center .intro { color: var(--muted); margin: 0; flex: 1; }
.toolbar { display: flex; align-items: center; gap: 1rem; margin-bottom: 1.25rem; }
.btn-refresh {
  background: transparent;
  border: 1px solid var(--border);
  color: var(--text);
  padding: 0.45rem 0.85rem;
}
.grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1rem;
}
.panel {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem;
  min-height: 280px;
  display: flex;
  flex-direction: column;
}
.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 0.75rem;
}
.panel-head h2 {
  margin: 0;
  font-size: 1rem;
  display: flex;
  align-items: center;
  gap: 0.4rem;
}
.count-pill {
  background: #e0e7ff;
  color: #3730a3;
  font-size: 0.75rem;
  font-weight: 700;
  padding: 0.15rem 0.55rem;
  border-radius: 999px;
}
.count-pill.warn { background: #fef3c7; color: #92400e; }
.item-list { display: flex; flex-direction: column; gap: 0.5rem; flex: 1; }
.item-card {
  text-align: left;
  width: 100%;
  background: var(--bg);
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 0.65rem 0.75rem;
  cursor: pointer;
}
.item-card:hover { border-color: #c7d2fe; background: #f8fafc; }
.item-top { display: flex; gap: 0.4rem; align-items: center; margin-bottom: 0.25rem; flex-wrap: wrap; }
.type-tag, .status-tag, .time-tag {
  font-size: 0.68rem;
  font-weight: 600;
  text-transform: uppercase;
  letter-spacing: 0.03em;
  color: var(--muted);
}
.item-title { font-weight: 600; font-size: 0.9rem; }
.item-sub { font-size: 0.8rem; color: var(--muted); margin-top: 0.2rem; }
.urgency-tag {
  font-size: 0.68rem;
  font-weight: 700;
  padding: 0.1rem 0.4rem;
  border-radius: 4px;
}
.u-high { background: #fee2e2; color: #991b1b; }
.u-medium { background: #fef3c7; color: #92400e; }
.u-low { background: #e5e7eb; color: #374151; }
.empty, .loading { color: var(--muted); font-size: 0.85rem; padding: 0.5rem 0; }
@media (max-width: 900px) {
  .grid { grid-template-columns: 1fr; }
}
</style>
