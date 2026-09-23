<template>
  <div class="weekly-report">
    <div class="toolbar no-print">
      <p class="intro">
        At-a-glance Jira report for your weekly team sit-down — person, project, and day wise.
      </p>
      <button class="btn-outline" :disabled="loading" @click="loadReport">
        <i class="ti" :class="loading ? 'ti-loader' : 'ti-refresh'"></i>
        {{ loading ? 'Loading…' : 'Refresh' }}
      </button>
      <button class="btn-outline" :disabled="!report.narrative" @click="copySummary">
        <i class="ti ti-copy"></i> {{ copied ? 'Copied' : 'Copy summary' }}
      </button>
      <button class="btn-outline" @click="printReport">
        <i class="ti ti-printer"></i> Print
      </button>
    </div>

    <div class="filters-bar no-print">
      <div class="week-toggles">
        <button type="button" class="chip" :class="{ active: weekMode === 'previous' }" @click="setWeek('previous')">
          Previous week
        </button>
        <button type="button" class="chip" :class="{ active: weekMode === 'current' }" @click="setWeek('current')">
          Current week
        </button>
        <button type="button" class="chip" :class="{ active: weekMode === 'custom' }" @click="weekMode = 'custom'">
          Custom
        </button>
      </div>
      <label class="filter-field">
        <span>From</span>
        <input v-model="from" type="date" @change="weekMode = 'custom'" />
      </label>
      <label class="filter-field">
        <span>To</span>
        <input v-model="to" type="date" @change="weekMode = 'custom'" />
      </label>
      <label class="filter-field">
        <span>Project</span>
        <select v-model="project" @change="loadReport">
          <option value="all">All active</option>
          <option v-for="p in projects" :key="p" :value="p">{{ projectLabel(p) }}</option>
        </select>
      </label>
      <button type="button" class="btn-outline" :disabled="loading" @click="loadReport">
        Update
      </button>
    </div>

    <p v-if="error" class="error">{{ error }}</p>
    <div v-else-if="loading && !report.from" class="loading">Building weekly report…</div>

    <template v-else-if="report.from">
      <p class="meta">
        Report window <strong>{{ report.from }}</strong> → <strong>{{ report.to }}</strong>
        · vs prior {{ report.priorFrom }} → {{ report.priorTo }}
        <span v-if="report.truncated"> · data capped at 5000 resolved</span>
      </p>

      <section class="kpi-strip">
        <div class="kpi">
          <span class="kpi-label">Done</span>
          <span class="kpi-val">{{ report.doneThisWeek }}</span>
          <span class="kpi-delta" :class="deltaClass(report.doneDelta)">
            {{ signed(report.doneDelta) }} vs prior
          </span>
        </div>
        <div class="kpi">
          <span class="kpi-label">Open now</span>
          <span class="kpi-val">{{ report.openNow }}</span>
        </div>
        <div class="kpi warn">
          <span class="kpi-label">Stale (≥{{ report.staleDays }}d)</span>
          <span class="kpi-val">{{ report.staleOpen }}</span>
        </div>
        <div class="kpi danger">
          <span class="kpi-label">Overdue</span>
          <span class="kpi-val">{{ report.overdueOpen }}</span>
        </div>
        <div class="kpi">
          <span class="kpi-label">Unassigned</span>
          <span class="kpi-val">{{ report.unassignedOpen }}</span>
        </div>
      </section>

      <section class="panel">
        <h2><i class="ti ti-calendar"></i> Date-wise (done)</h2>
        <div v-if="!report.daily?.length" class="empty">No daily data.</div>
        <div v-else class="bar-chart">
          <div
            v-for="bucket in report.daily"
            :key="bucket.key"
            class="bar-col"
            :title="`${bucket.label}: ${bucket.count}`"
          >
            <span v-if="bucket.count > 0" class="bar-count">{{ bucket.count }}</span>
            <div class="bar-fill" :style="{ height: barHeight(bucket.count) + '%' }"></div>
            <span class="bar-label">{{ bucket.label }}</span>
          </div>
        </div>
      </section>

      <section class="panel">
        <h2><i class="ti ti-folders"></i> Project-wise</h2>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Project</th>
                <th>Done</th>
                <th>Open</th>
                <th>Stale</th>
                <th>Overdue</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in report.byProject" :key="row.projectKey">
                <td><strong>{{ row.label || row.projectKey }}</strong></td>
                <td>{{ row.done }}</td>
                <td>{{ row.open }}</td>
                <td :class="{ hot: row.stale > 0 }">{{ row.stale }}</td>
                <td :class="{ hot: row.overdue > 0 }">{{ row.overdue }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <section class="panel">
        <h2><i class="ti ti-users"></i> Person-wise</h2>
        <div class="person-grid">
          <div v-for="person in report.byPerson" :key="person.name" class="person-card">
            <div class="pie" :style="{ background: pieGradient(person) }" />
            <div class="person-meta">
              <div class="person-name">{{ person.name }}</div>
              <div class="person-line">Done {{ person.done }} · Open {{ person.open }}</div>
              <div class="person-line muted">Stale {{ person.stale }} · Overdue {{ person.overdue }}</div>
            </div>
          </div>
        </div>
      </section>

      <div class="discuss-grid">
        <section class="panel">
          <h2><i class="ti ti-hourglass"></i> Discuss — stale to chase</h2>
          <ul v-if="report.staleIssues?.length" class="issue-list">
            <li v-for="issue in report.staleIssues" :key="issue.issueKey">
              <a v-if="issue.jiraUrl" :href="issue.jiraUrl" target="_blank" rel="noopener">{{ issue.issueKey }}</a>
              <strong v-else>{{ issue.issueKey }}</strong>
              <span class="tag">{{ issue.daysStale }}d</span>
              <span class="assignee">{{ issue.assignee }}</span>
              <div class="summary">{{ issue.summary }}</div>
            </li>
          </ul>
          <p v-else class="empty">No stale open issues.</p>
        </section>

        <section class="panel">
          <h2><i class="ti ti-alert-triangle"></i> Discuss — overdue to escalate</h2>
          <ul v-if="report.overdueIssues?.length" class="issue-list">
            <li v-for="issue in report.overdueIssues" :key="issue.issueKey">
              <a v-if="issue.jiraUrl" :href="issue.jiraUrl" target="_blank" rel="noopener">{{ issue.issueKey }}</a>
              <strong v-else>{{ issue.issueKey }}</strong>
              <span class="tag danger">due {{ issue.dueDate || '—' }}</span>
              <span class="assignee">{{ issue.assignee }}</span>
              <div class="summary">{{ issue.summary }}</div>
            </li>
          </ul>
          <p v-else class="empty">No overdue open issues.</p>
        </section>
      </div>

      <section class="panel">
        <h2><i class="ti ti-trophy"></i> Top contributors (done)</h2>
        <div v-if="!report.topContributors?.length" class="empty">None in this range.</div>
        <ol v-else class="contrib-list">
          <li v-for="c in report.topContributors" :key="c.name">
            <strong>{{ c.name }}</strong> — {{ c.done }}
          </li>
        </ol>
      </section>

      <section class="panel summary-panel">
        <h2><i class="ti ti-notes"></i> Meeting summary</h2>
        <pre class="narrative">{{ report.narrative }}</pre>
      </section>
    </template>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import api from '@/api/client'

const loading = ref(false)
const error = ref('')
const copied = ref(false)
const weekMode = ref('previous')
const from = ref('')
const to = ref('')
const project = ref('all')
const projects = ref([])

const report = reactive({
  from: '',
  to: '',
  priorFrom: '',
  priorTo: '',
  staleDays: 3,
  doneThisWeek: 0,
  donePriorWeek: 0,
  doneDelta: 0,
  openNow: 0,
  staleOpen: 0,
  overdueOpen: 0,
  unassignedOpen: 0,
  truncated: false,
  daily: [],
  byProject: [],
  byPerson: [],
  staleIssues: [],
  overdueIssues: [],
  topContributors: [],
  narrative: ''
})

const maxDaily = computed(() =>
  Math.max(1, ...(report.daily || []).map(b => b.count || 0))
)

onMounted(async () => {
  await loadProjects()
  setWeek('previous')
})

function mondayOf(date) {
  const d = new Date(date)
  const day = d.getDay()
  const diff = day === 0 ? -6 : 1 - day
  d.setDate(d.getDate() + diff)
  d.setHours(0, 0, 0, 0)
  return d
}

function toIso(d) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function setWeek(mode) {
  weekMode.value = mode
  const today = new Date()
  const thisMonday = mondayOf(today)
  if (mode === 'current') {
    from.value = toIso(thisMonday)
    const sunday = new Date(thisMonday)
    sunday.setDate(sunday.getDate() + 6)
    to.value = toIso(sunday)
  } else if (mode === 'previous') {
    const prevMonday = new Date(thisMonday)
    prevMonday.setDate(prevMonday.getDate() - 7)
    const prevSunday = new Date(prevMonday)
    prevSunday.setDate(prevSunday.getDate() + 6)
    from.value = toIso(prevMonday)
    to.value = toIso(prevSunday)
  }
  loadReport()
}

function projectLabel(key) {
  if (key === 'DO') return 'DO · MiME Connect'
  return key
}

function barHeight(count) {
  return Math.max(count > 0 ? 4 : 2, Math.round((count / maxDaily.value) * 100))
}

function pieGradient(person) {
  const total = (person.done || 0) + (person.open || 0)
  if (!total) return 'conic-gradient(#e5e7eb 0deg 360deg)'
  const doneDeg = (person.done / total) * 360
  if (person.done <= 0) return 'conic-gradient(#f59e0b 0deg 360deg)'
  if (person.open <= 0) return 'conic-gradient(#2684ff 0deg 360deg)'
  return `conic-gradient(#2684ff 0deg ${doneDeg}deg, #f59e0b ${doneDeg}deg 360deg)`
}

function signed(n) {
  if (n > 0) return `+${n}`
  return String(n ?? 0)
}

function deltaClass(n) {
  if (n > 0) return 'up'
  if (n < 0) return 'down'
  return ''
}

async function loadProjects() {
  try {
    const res = await api.get('/api/jira/filters', { params: { excludeDone: true } })
    projects.value = res.data.projects || []
  } catch {
    projects.value = ['DO', 'CCL', 'KTBL', 'CCDL']
  }
}

async function loadReport() {
  if (!from.value || !to.value) return
  loading.value = true
  error.value = ''
  try {
    const res = await api.get('/api/jira/stats/weekly', {
      params: {
        from: from.value,
        to: to.value,
        project: project.value === 'all' ? undefined : project.value
      }
    })
    Object.assign(report, res.data)
  } catch (e) {
    error.value = e.response?.data?.message || e.message || 'Failed to load weekly report'
  } finally {
    loading.value = false
  }
}

async function copySummary() {
  if (!report.narrative) return
  try {
    await navigator.clipboard.writeText(report.narrative)
    copied.value = true
    setTimeout(() => { copied.value = false }, 2000)
  } catch {
    error.value = 'Could not copy to clipboard'
  }
}

function printReport() {
  window.print()
}
</script>

<style scoped>
.weekly-report { display: flex; flex-direction: column; gap: 1rem; }
.toolbar, .filters-bar {
  display: flex; flex-wrap: wrap; align-items: center; gap: 0.65rem;
}
.intro { margin: 0; flex: 1; min-width: 220px; color: var(--muted); }
.meta { margin: 0; font-size: 0.85rem; color: var(--muted); }
.error { color: #b42318; margin: 0; }
.loading, .empty { color: var(--muted); padding: 0.75rem 0; }

.week-toggles { display: flex; flex-wrap: wrap; gap: 0.35rem; }
.chip {
  border: 1px solid var(--border); background: var(--surface, #fff);
  border-radius: 999px; padding: 0.35rem 0.75rem; cursor: pointer; font-size: 0.82rem;
}
.chip.active { background: #2684ff; color: #fff; border-color: #2684ff; }

.filter-field {
  display: flex; flex-direction: column; gap: 0.2rem; font-size: 0.75rem; color: var(--muted);
}
.filter-field select,
.filter-field input[type="date"] {
  border: 1px solid var(--border); border-radius: 8px;
  padding: 0.4rem 0.55rem; background: var(--surface, #fff); color: inherit;
}

.kpi-strip {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));
  gap: 0.75rem;
}
.kpi {
  background: var(--surface, #fff);
  border: 1px solid var(--border);
  border-radius: 10px;
  padding: 0.85rem 1rem;
}
.kpi.warn { border-color: #fcd34d; background: #fffbeb; }
.kpi.danger { border-color: #fca5a5; background: #fef2f2; }
.kpi-label { display: block; font-size: 0.75rem; color: var(--muted); margin-bottom: 0.2rem; }
.kpi-val { font-size: 1.5rem; font-weight: 700; }
.kpi-delta { display: block; font-size: 0.75rem; margin-top: 0.2rem; color: var(--muted); }
.kpi-delta.up { color: #059669; }
.kpi-delta.down { color: #dc2626; }

.panel {
  background: var(--surface, #fff);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem 1.15rem;
}
.panel h2 {
  margin: 0 0 0.75rem;
  font-size: 1rem;
  display: flex; align-items: center; gap: 0.4rem;
}

.bar-chart {
  display: flex; align-items: flex-end; gap: 6px; height: 160px; overflow-x: auto;
}
.bar-col {
  flex: 1 0 auto; min-width: 36px; max-width: 72px;
  display: flex; flex-direction: column; align-items: center;
  height: 100%; justify-content: flex-end;
}
.bar-count { font-size: 0.65rem; font-weight: 700; color: var(--muted); }
.bar-fill {
  width: 100%; min-height: 2px; background: #2684ff;
  border-radius: 4px 4px 0 0;
}
.bar-label {
  font-size: 0.62rem; color: var(--muted); margin-top: 0.3rem;
  writing-mode: vertical-rl; transform: rotate(180deg); max-height: 4.5rem;
}

.table-wrap { overflow-x: auto; }
table { width: 100%; border-collapse: collapse; font-size: 0.9rem; }
th, td { text-align: left; padding: 0.55rem 0.6rem; border-bottom: 1px solid var(--border); }
th { font-size: 0.75rem; text-transform: uppercase; color: var(--muted); }
td.hot { color: #b42318; font-weight: 700; }

.person-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: 0.75rem;
}
.person-card {
  display: flex; gap: 0.75rem; align-items: center;
  border: 1px solid var(--border); border-radius: 10px; padding: 0.7rem;
  background: var(--bg, #f8fafc);
}
.pie {
  width: 64px; height: 64px; border-radius: 50%; flex-shrink: 0;
}
.person-name { font-weight: 700; font-size: 0.9rem; }
.person-line { font-size: 0.8rem; }
.person-line.muted { color: var(--muted); font-size: 0.75rem; }

.discuss-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 1rem;
}
@media (max-width: 900px) {
  .discuss-grid { grid-template-columns: 1fr; }
}

.issue-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 0.65rem; }
.issue-list li { font-size: 0.88rem; }
.issue-list a { font-weight: 700; color: #2684ff; text-decoration: none; }
.tag {
  display: inline-block; margin-left: 0.35rem;
  font-size: 0.72rem; font-weight: 700; background: #fff4d6;
  padding: 0.1rem 0.4rem; border-radius: 4px;
}
.tag.danger { background: #fee2e2; color: #b42318; }
.assignee { margin-left: 0.35rem; color: var(--muted); font-size: 0.8rem; }
.summary { color: var(--muted); margin-top: 0.15rem; }

.contrib-list { margin: 0; padding-left: 1.2rem; }
.narrative {
  margin: 0; white-space: pre-wrap; font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 0.82rem; line-height: 1.45; background: var(--bg, #f8fafc);
  border-radius: 8px; padding: 0.85rem 1rem; max-height: 28rem; overflow: auto;
}

@media print {
  .no-print { display: none !important; }
  .weekly-report { gap: 0.75rem; }
  .panel, .kpi { break-inside: avoid; box-shadow: none; }
  .narrative { max-height: none; overflow: visible; }
}
</style>
