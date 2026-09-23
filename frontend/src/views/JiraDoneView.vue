<template>
  <div class="jira-done-view">
    <div class="toolbar">
      <p class="intro">
        Completed issues by resolution date — day, week, month, or year for DO (MiME Connect), CCL, KTBL, and CCDL.
      </p>
      <button class="btn-outline" :disabled="loading" @click="loadStats">
        <i class="ti" :class="loading ? 'ti-loader' : 'ti-refresh'"></i>
        {{ loading ? 'Loading…' : 'Refresh' }}
      </button>
    </div>

    <section class="done-panel">
      <div class="done-head">
        <h2><i class="ti ti-chart-bar"></i> Done throughput</h2>
        <span class="done-total">{{ stats.totalDone ?? 0 }} completed</span>
      </div>

      <div class="filters-bar">
        <label class="filter-field">
          <span>Group by</span>
          <select v-model="groupBy">
            <option value="day">Day</option>
            <option value="week">Week</option>
            <option value="month">Month</option>
            <option value="year">Year</option>
          </select>
        </label>
        <label class="filter-field">
          <span>Project</span>
          <select v-model="project">
            <option value="all">All active</option>
            <option v-for="p in projects" :key="p" :value="p">{{ projectLabel(p) }}</option>
          </select>
        </label>
        <label class="filter-field">
          <span>From</span>
          <input v-model="from" type="date" />
        </label>
        <label class="filter-field">
          <span>To</span>
          <input v-model="to" type="date" />
        </label>
        <button type="button" class="btn-outline" :disabled="loading" @click="loadStats">
          <i class="ti ti-chart-bar"></i> Update chart
        </button>
      </div>

      <p v-if="error" class="done-error">{{ error }}</p>
      <p v-else class="done-meta">
        Resolved {{ stats.from || '—' }} → {{ stats.to || '—' }}
        <span v-if="stats.truncated"> · capped at 5000 issues</span>
      </p>

      <div v-if="loading && !stats.buckets?.length" class="loading">Loading done chart…</div>
      <div v-else-if="!stats.buckets?.length" class="empty-chart">No completed issues in this range.</div>
      <div v-else class="bar-chart" :class="`group-${groupBy}`">
        <div
          v-for="bucket in stats.buckets"
          :key="bucket.key"
          class="bar-col"
          :title="`${bucket.label}: ${bucket.count} done`"
        >
          <span v-if="bucket.count > 0" class="bar-count">{{ bucket.count }}</span>
          <div class="bar-fill" :style="{ height: barHeight(bucket.count) + '%' }"></div>
          <span class="bar-label">{{ bucket.label }}</span>
        </div>
      </div>

      <div v-if="Object.keys(stats.byProject || {}).length" class="project-breakdown">
        <div v-for="(count, key) in stats.byProject" :key="key" class="proj-chip">
          <strong>{{ projectLabel(key) }}</strong> {{ count }}
        </div>
      </div>
    </section>

    <section class="done-panel user-panel">
      <div class="done-head">
        <h2><i class="ti ti-chart-pie"></i> By assignee</h2>
        <span class="done-total">Done in range · Open now</span>
      </div>
      <p class="done-meta">
        Each pie is Done (blue) vs Undone/open (amber) for that person.
        Done uses the date range above; open is the current backlog.
      </p>

      <div v-if="loading && !stats.byUser?.length" class="loading">Loading assignee pies…</div>
      <div v-else-if="!stats.byUser?.length" class="empty-chart">No assignee data for this filter.</div>
      <div v-else class="user-grid">
        <div v-for="user in stats.byUser" :key="user.name" class="user-card">
          <div
            class="pie"
            :style="{ background: pieGradient(user) }"
            :title="`${user.name}: Done ${user.done}, Open ${user.open}`"
          />
          <div class="user-meta">
            <div class="user-name">{{ user.name }}</div>
            <div class="user-counts">
              <span class="legend done"><i></i> Done {{ user.done }} ({{ pct(user.done, user.total) }}%)</span>
              <span class="legend open"><i></i> Open {{ user.open }} ({{ pct(user.open, user.total) }}%)</span>
            </div>
            <div class="user-total">Total {{ user.total }}</div>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import api from '@/api/client'

const loading = ref(false)
const error = ref('')
const groupBy = ref('month')
const project = ref('all')
const from = ref('')
const to = ref('')
const projects = ref([])

const stats = reactive({
  totalDone: 0,
  truncated: false,
  from: '',
  to: '',
  buckets: [],
  byProject: {},
  byUser: []
})

const maxCount = computed(() =>
  Math.max(1, ...(stats.buckets || []).map(b => b.count || 0))
)

onMounted(async () => {
  setDefaultRange()
  await loadProjects()
  await loadStats()
})

watch(groupBy, () => {
  setDefaultRange()
  loadStats()
})

function setDefaultRange() {
  const toDate = new Date()
  const fromDate = new Date(toDate)
  if (groupBy.value === 'day') fromDate.setDate(fromDate.getDate() - 29)
  else if (groupBy.value === 'week') fromDate.setDate(fromDate.getDate() - 11 * 7)
  else if (groupBy.value === 'year') fromDate.setFullYear(fromDate.getFullYear() - 4, 0, 1)
  else fromDate.setMonth(fromDate.getMonth() - 11, 1)
  to.value = toIsoDate(toDate)
  from.value = toIsoDate(fromDate)
}

function toIsoDate(d) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function projectLabel(key) {
  if (key === 'DO') return 'DO · MiME Connect'
  return key
}

function barHeight(count) {
  return Math.max(count > 0 ? 4 : 2, Math.round((count / maxCount.value) * 100))
}

function pct(part, total) {
  if (!total) return 0
  return Math.round((part / total) * 100)
}

function pieGradient(user) {
  const total = user.total || 0
  if (!total) return 'conic-gradient(#e5e7eb 0deg 360deg)'
  const doneDeg = (user.done / total) * 360
  if (user.done <= 0) return 'conic-gradient(#f59e0b 0deg 360deg)'
  if (user.open <= 0) return 'conic-gradient(#2684ff 0deg 360deg)'
  return `conic-gradient(#2684ff 0deg ${doneDeg}deg, #f59e0b ${doneDeg}deg 360deg)`
}

async function loadProjects() {
  try {
    const res = await api.get('/api/jira/filters', { params: { excludeDone: true } })
    projects.value = res.data.projects || []
  } catch {
    projects.value = ['DO', 'CCL', 'KTBL', 'CCDL']
  }
}

async function loadStats() {
  loading.value = true
  error.value = ''
  try {
    const res = await api.get('/api/jira/stats/done', {
      params: {
        groupBy: groupBy.value,
        project: project.value === 'all' ? undefined : project.value,
        from: from.value || undefined,
        to: to.value || undefined
      }
    })
    Object.assign(stats, {
      totalDone: res.data.totalDone || 0,
      truncated: !!res.data.truncated,
      from: res.data.from || '',
      to: res.data.to || '',
      buckets: res.data.buckets || [],
      byProject: res.data.byProject || {},
      byUser: res.data.byUser || []
    })
  } catch (e) {
    error.value = e.response?.data?.message || e.message || 'Failed to load done chart'
    stats.buckets = []
    stats.byUser = []
    stats.totalDone = 0
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.jira-done-view { display: flex; flex-direction: column; gap: 1rem; }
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
.filter-field select,
.filter-field input[type="date"] {
  border: 1px solid var(--border); border-radius: 8px;
  padding: 0.4rem 0.55rem; background: var(--surface, #fff); color: inherit;
}

.done-meta { margin: 0 0 0.75rem; font-size: 0.82rem; color: var(--muted); }
.done-error { margin: 0 0 0.75rem; color: #b42318; font-size: 0.88rem; }
.empty-chart, .loading { padding: 1.5rem; text-align: center; color: var(--muted); }

.bar-chart {
  display: flex; align-items: flex-end; gap: 6px; height: 200px;
  overflow-x: auto; padding: 0.25rem 0 0.15rem;
}
.bar-chart.group-day { gap: 3px; }
.bar-col {
  flex: 1 0 auto; min-width: 28px; max-width: 72px;
  display: flex; flex-direction: column; align-items: center;
  height: 100%; justify-content: flex-end;
}
.bar-chart.group-day .bar-col { min-width: 18px; max-width: 28px; }
.bar-count { font-size: 0.65rem; font-weight: 700; color: var(--muted); margin-bottom: 0.15rem; }
.bar-fill {
  width: 100%; min-height: 2px; background: #2684ff;
  border-radius: 4px 4px 0 0; transition: height 0.25s ease;
}
.bar-label {
  font-size: 0.62rem; color: var(--muted); margin-top: 0.3rem; white-space: nowrap;
}
.bar-chart.group-day .bar-label,
.bar-chart.group-week .bar-label {
  writing-mode: vertical-rl; transform: rotate(180deg); max-height: 4.5rem;
}

.project-breakdown {
  display: flex; flex-wrap: wrap; gap: 0.45rem; margin-top: 0.85rem;
}
.proj-chip {
  font-size: 0.78rem; background: var(--bg); border-radius: 999px;
  padding: 0.25rem 0.65rem; color: var(--muted);
}
.proj-chip strong { margin-right: 0.25rem; }

.user-panel { margin-top: 0; }
.user-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 0.85rem;
}
.user-card {
  display: flex;
  align-items: center;
  gap: 0.85rem;
  padding: 0.75rem;
  border: 1px solid var(--border);
  border-radius: 10px;
  background: var(--bg, #f8fafc);
}
.pie {
  width: 96px;
  height: 96px;
  border-radius: 50%;
  flex-shrink: 0;
  box-shadow: inset 0 0 0 1px rgba(0, 0, 0, 0.06);
}
.user-meta { min-width: 0; flex: 1; }
.user-name {
  font-weight: 700;
  font-size: 0.9rem;
  margin-bottom: 0.35rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.user-counts {
  display: flex;
  flex-direction: column;
  gap: 0.2rem;
  font-size: 0.78rem;
  color: var(--muted);
}
.legend { display: inline-flex; align-items: center; gap: 0.35rem; }
.legend i {
  width: 0.55rem;
  height: 0.55rem;
  border-radius: 2px;
  display: inline-block;
}
.legend.done i { background: #2684ff; }
.legend.open i { background: #f59e0b; }
.user-total {
  margin-top: 0.35rem;
  font-size: 0.75rem;
  font-weight: 600;
  color: var(--muted);
}
</style>
