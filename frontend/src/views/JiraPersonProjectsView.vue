<template>
  <div class="jira-person-view">
    <div class="toolbar">
      <p class="intro">
        Select a person to see how their synced Jira issues break down by project (CCL, DO, CCDL, KTBL, …).
      </p>
      <button class="btn-outline" :disabled="loading" @click="reload">
        <i class="ti" :class="loading ? 'ti-loader' : 'ti-refresh'"></i>
        {{ loading ? 'Loading…' : 'Refresh' }}
      </button>
    </div>

    <section class="done-panel">
      <div class="done-head">
        <h2><i class="ti ti-user"></i> Person × projects</h2>
        <span class="done-total" v-if="stats.assigneeDisplayName">
          {{ stats.assigneeDisplayName }} · {{ chartMetricTotal }} {{ excludeDone ? 'open' : 'total' }}
        </span>
      </div>

      <div class="filters-bar">
        <label class="filter-field grow">
          <span>Assignee</span>
          <select v-model="assignee" @change="loadStats">
            <option disabled value="">Select a person…</option>
            <option
              v-for="a in assignees"
              :key="a.email || a.displayName"
              :value="assigneeValue(a)"
            >
              {{ a.displayName }}{{ a.openCount != null ? ` (${a.openCount})` : '' }}
            </option>
          </select>
        </label>
        <label class="filter-check">
          <input v-model="excludeDone" type="checkbox" @change="loadStats" />
          <span>Hide done</span>
        </label>
        <button type="button" class="btn-outline" :disabled="loading || !assignee" @click="loadStats">
          <i class="ti ti-chart-bar"></i> Update chart
        </button>
      </div>

      <p v-if="error" class="done-error">{{ error }}</p>
      <p v-else-if="stats.assigneeDisplayName" class="done-meta">
        {{ excludeDone ? 'Open issues only' : 'Open + done (synced)' }}
        · Open {{ stats.totals?.open ?? 0 }}
        · Done {{ stats.totals?.done ?? 0 }}
        · Total {{ stats.totals?.total ?? 0 }}
      </p>

      <div v-if="!assignee" class="empty-chart">Pick an assignee to load the project chart.</div>
      <div v-else-if="loading && !stats.projects?.length" class="loading">Loading person projects…</div>
      <div v-else-if="!stats.projects?.length" class="empty-chart">No issues for this person with the current filter.</div>
      <div v-else class="bar-chart">
        <div
          v-for="row in stats.projects"
          :key="row.projectKey"
          class="bar-col"
          :title="`${row.label}: open ${row.open}, done ${row.done}, total ${row.total}`"
        >
          <span v-if="barValue(row) > 0" class="bar-count">{{ barValue(row) }}</span>
          <div class="bar-stack">
            <div
              v-if="!excludeDone && row.done > 0"
              class="bar-fill done"
              :style="{ height: barHeight(row.done) + '%' }"
            />
            <div
              v-if="row.open > 0 || (excludeDone && barValue(row) === 0)"
              class="bar-fill open"
              :style="{ height: barHeight(row.open) + '%' }"
            />
          </div>
          <span class="bar-label">{{ row.projectKey }}</span>
        </div>
      </div>

      <div v-if="stats.projects?.length" class="legend-row">
        <span class="legend open"><i></i> Open</span>
        <span v-if="!excludeDone" class="legend done"><i></i> Done</span>
      </div>

      <div v-if="stats.projects?.length" class="project-breakdown">
        <div v-for="row in stats.projects" :key="row.projectKey + '-chip'" class="proj-chip">
          <strong>{{ row.label }}</strong>
          <span v-if="excludeDone">{{ row.open }} open</span>
          <span v-else>open {{ row.open }} · done {{ row.done }} · {{ row.total }}</span>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import api from '@/api/client'

const loading = ref(false)
const error = ref('')
const assignee = ref('')
const excludeDone = ref(true)
const assignees = ref([])

const stats = reactive({
  assignee: '',
  assigneeDisplayName: '',
  excludeDone: true,
  projects: [],
  totals: { open: 0, done: 0, total: 0 }
})

const maxCount = computed(() => {
  const rows = stats.projects || []
  if (!rows.length) return 1
  if (excludeDone.value) {
    return Math.max(1, ...rows.map(r => r.open || 0))
  }
  // Stacked open+done: scale to max total so stacks fit
  return Math.max(1, ...rows.map(r => r.total || 0))
})

const chartMetricTotal = computed(() =>
  excludeDone.value ? (stats.totals?.open ?? 0) : (stats.totals?.total ?? 0)
)

onMounted(async () => {
  await loadAssignees()
  if (assignee.value) await loadStats()
})

function assigneeValue(a) {
  if (a.email === '__unassigned__' || a.displayName === '(Unassigned)') return '__unassigned__'
  return a.email || a.displayName
}

function barValue(row) {
  return excludeDone.value ? (row.open || 0) : (row.total || 0)
}

function barHeight(count) {
  return Math.max(count > 0 ? 4 : 0, Math.round((count / maxCount.value) * 100))
}

async function loadAssignees() {
  try {
    const res = await api.get('/api/jira/filters', { params: { excludeDone: true } })
    assignees.value = res.data.assignees || []
    if (!assignee.value && assignees.value.length) {
      const first = assignees.value.find(a => (a.openCount || 0) > 0) || assignees.value[0]
      assignee.value = assigneeValue(first)
    }
  } catch (e) {
    error.value = e.response?.data?.message || e.message || 'Failed to load assignees'
    assignees.value = []
  }
}

async function reload() {
  await loadAssignees()
  if (assignee.value) await loadStats()
}

async function loadStats() {
  if (!assignee.value) return
  loading.value = true
  error.value = ''
  try {
    const res = await api.get('/api/jira/stats/person-projects', {
      params: {
        assignee: assignee.value,
        excludeDone: excludeDone.value
      }
    })
    Object.assign(stats, {
      assignee: res.data.assignee || '',
      assigneeDisplayName: res.data.assigneeDisplayName || '',
      excludeDone: !!res.data.excludeDone,
      projects: res.data.projects || [],
      totals: res.data.totals || { open: 0, done: 0, total: 0 }
    })
  } catch (e) {
    error.value = e.response?.data?.message || e.message || 'Failed to load person projects'
    stats.projects = []
    stats.totals = { open: 0, done: 0, total: 0 }
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.jira-person-view { display: flex; flex-direction: column; gap: 1rem; }
.toolbar {
  display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem;
}
.intro { margin: 0; color: var(--muted); flex: 1; min-width: 220px; }

.done-panel {
  background: var(--surface, #fff);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem 1.15rem 1.15rem;
}
.done-head {
  display: flex; align-items: center; justify-content: space-between; gap: 0.75rem; flex-wrap: wrap;
  margin-bottom: 0.75rem;
}
.done-head h2 {
  margin: 0; font-size: 1rem; display: flex; align-items: center; gap: 0.4rem;
}
.done-total { font-size: 0.85rem; font-weight: 700; color: var(--muted); }

.filters-bar {
  display: flex; flex-wrap: wrap; gap: 0.65rem; align-items: end; margin-bottom: 0.5rem;
}
.filter-field {
  display: flex; flex-direction: column; gap: 0.2rem; font-size: 0.78rem; color: var(--muted);
}
.filter-field.grow { flex: 1; min-width: 200px; }
.filter-field select {
  border: 1px solid var(--border); border-radius: 8px;
  padding: 0.4rem 0.55rem; background: var(--surface, #fff); color: inherit;
}
.filter-check {
  display: inline-flex; align-items: center; gap: 0.4rem;
  font-size: 0.85rem; color: var(--muted); padding-bottom: 0.35rem;
}

.done-meta { margin: 0 0 0.75rem; font-size: 0.82rem; color: var(--muted); }
.done-error { margin: 0 0 0.75rem; color: #b42318; font-size: 0.88rem; }
.empty-chart, .loading { padding: 1.5rem; text-align: center; color: var(--muted); }

.bar-chart {
  display: flex; align-items: flex-end; gap: 10px; height: 220px;
  overflow-x: auto; padding: 0.25rem 0 0.15rem;
}
.bar-col {
  flex: 1 0 auto; min-width: 56px; max-width: 100px;
  display: flex; flex-direction: column; align-items: center;
  height: 100%; justify-content: flex-end;
}
.bar-count { font-size: 0.7rem; font-weight: 700; color: var(--muted); margin-bottom: 0.15rem; }
.bar-stack {
  width: 100%;
  height: 100%;
  max-height: calc(100% - 1.6rem);
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  border-radius: 4px 4px 0 0;
  overflow: hidden;
}
.bar-fill {
  width: 100%; min-height: 2px; transition: height 0.25s ease;
}
.bar-fill.open { background: #f59e0b; }
.bar-fill.done { background: #2684ff; }
.bar-label {
  font-size: 0.72rem; font-weight: 600; color: var(--muted); margin-top: 0.35rem; white-space: nowrap;
}

.legend-row {
  display: flex; gap: 1rem; margin-top: 0.75rem; font-size: 0.78rem; color: var(--muted);
}
.legend { display: inline-flex; align-items: center; gap: 0.35rem; }
.legend i {
  width: 0.55rem; height: 0.55rem; border-radius: 2px; display: inline-block;
}
.legend.open i { background: #f59e0b; }
.legend.done i { background: #2684ff; }

.project-breakdown {
  display: flex; flex-wrap: wrap; gap: 0.45rem; margin-top: 0.85rem;
}
.proj-chip {
  font-size: 0.78rem; background: var(--bg); border-radius: 999px;
  padding: 0.25rem 0.65rem; color: var(--muted);
}
.proj-chip strong { margin-right: 0.35rem; }
</style>
