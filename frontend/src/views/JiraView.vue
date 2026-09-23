<template>
  <div class="jira-view">
    <div class="toolbar">
      <p class="intro">
        Synced Jira issues from DO (MiME Connect), CCL, KTBL, and CCDL — filter by date, assignee, and status.
      </p>
      <button class="btn-refresh" :disabled="loading" @click="refresh">
        <i class="ti ti-refresh"></i> Refresh
      </button>
      <button class="btn-outline" :disabled="exporting || loading" @click="exportExcel">
        <i class="ti" :class="exporting ? 'ti-loader' : 'ti-file-spreadsheet'"></i>
        {{ exporting ? 'Exporting…' : 'Export Excel' }}
      </button>
      <button class="btn-outline" :disabled="syncing" @click="syncNow">
        <i class="ti ti-cloud-download"></i> {{ syncing ? 'Syncing…' : 'Sync now' }}
      </button>
    </div>

    <p v-if="exportError" class="export-error">{{ exportError }}</p>

    <div class="filters-bar">
      <label class="search-field">
        <i class="ti ti-search"></i>
        <input
          v-model="q"
          type="search"
          placeholder="Search key, summary, assignee, status…"
          @keydown.enter="applyFilters"
        />
      </label>

      <label class="filter-field">
        <span>Project</span>
        <select v-model="project">
          <option value="all">All</option>
          <option v-for="p in filterOptions.projects" :key="p" :value="p">
            {{ p }}{{ countsByProject[p] != null ? ` (${countsByProject[p]})` : '' }}
          </option>
        </select>
      </label>

      <label class="filter-field">
        <span>Status</span>
        <select v-model="status">
          <option value="all">All</option>
          <option v-for="s in filterOptions.statuses" :key="s" :value="s">
            {{ s }}{{ countsByStatus[s] != null ? ` (${countsByStatus[s]})` : '' }}
          </option>
        </select>
      </label>

      <label class="filter-field">
        <span>Assignee</span>
        <select v-model="assignee">
          <option value="all">All</option>
          <option
            v-for="a in filterOptions.assignees"
            :key="a.email || a.displayName"
            :value="a.email"
          >
            {{ a.displayName }} ({{ a.openCount }})
          </option>
        </select>
      </label>

      <label class="filter-field">
        <span>Date field</span>
        <select v-model="dateField">
          <option value="updated">Updated</option>
          <option value="created">Created</option>
          <option value="due">Due date</option>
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

      <label class="filter-field">
        <span>Sort</span>
        <select v-model="sortBy">
          <option value="jiraUpdatedAt">Updated</option>
          <option value="jiraCreatedAt">Created</option>
          <option value="dueDate">Due</option>
          <option value="issueKey">Key</option>
          <option value="status">Status</option>
          <option value="assigneeDisplayName">Assignee</option>
          <option value="priority">Priority</option>
          <option value="projectKey">Project</option>
        </select>
      </label>

      <label class="filter-field">
        <span>Order</span>
        <select v-model="sortDir">
          <option value="desc">Newest first</option>
          <option value="asc">Oldest first</option>
        </select>
      </label>

      <label class="checkbox-field">
        <input v-model="excludeDone" type="checkbox" />
        <span>Hide Done</span>
      </label>

      <button v-if="hasActiveFilters" type="button" class="btn-clear" @click="clearFilters">
        <i class="ti ti-filter-off"></i> Clear
      </button>
    </div>

    <p class="filter-summary">
      Showing <strong>{{ totalElements }}</strong> issue{{ totalElements === 1 ? '' : 's' }}
      <span v-if="syncMessage" class="sync-msg"> — {{ syncMessage }}</span>
    </p>

    <div v-if="loading" class="loading">Loading Jira issues…</div>

    <div v-else class="table-wrap">
      <table class="data-table">
        <thead>
          <tr>
            <th>Key</th>
            <th>Summary</th>
            <th>Status</th>
            <th>Assignee</th>
            <th>Priority</th>
            <th>Updated</th>
            <th>Due</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="issue in issues" :key="issue.id">
            <td class="col-key">
              <span class="project-pill">{{ issue.projectKey }}</span>
              <strong>{{ issue.issueKey }}</strong>
            </td>
            <td class="col-summary" :title="issue.summary">{{ truncate(issue.summary, 90) }}</td>
            <td>
              <span class="status-badge" :class="statusClass(issue.statusCategory)">
                {{ issue.status || '—' }}
              </span>
            </td>
            <td>{{ issue.assigneeDisplayName || 'Unassigned' }}</td>
            <td>{{ issue.priority || '—' }}</td>
            <td class="col-date">{{ formatDate(issue.jiraUpdatedAt) }}</td>
            <td class="col-date" :class="{ overdue: isOverdue(issue) }">
              {{ issue.dueDate || '—' }}
            </td>
            <td class="col-actions">
              <a
                v-if="issue.jiraUrl"
                :href="issue.jiraUrl"
                target="_blank"
                rel="noopener"
                class="btn-icon"
                title="Open in Jira"
              >
                <i class="ti ti-external-link"></i>
              </a>
            </td>
          </tr>
          <tr v-if="!issues.length">
            <td colspan="8" class="empty">No issues match these filters.</td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="totalPages > 1" class="pager">
      <button type="button" class="btn-outline" :disabled="page <= 0" @click="page--">Prev</button>
      <span>Page {{ page + 1 }} / {{ totalPages }}</span>
      <button type="button" class="btn-outline" :disabled="page >= totalPages - 1" @click="page++">Next</button>
      <select v-model.number="pageSize" class="page-size">
        <option :value="25">25</option>
        <option :value="50">50</option>
        <option :value="100">100</option>
      </select>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import api from '@/api/client'
import { formatDateTime } from '@/utils/datetime'

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const syncing = ref(false)
const exporting = ref(false)
const exportError = ref('')
const syncMessage = ref('')
const issues = ref([])
const totalElements = ref(0)
const totalPages = ref(0)
const page = ref(0)
const pageSize = ref(25)
const countsByStatus = ref({})
const countsByProject = ref({})

const q = ref('')
const project = ref('all')
const status = ref('all')
const assignee = ref('all')
const dateField = ref('updated')
const from = ref('')
const to = ref('')
const sortBy = ref('jiraUpdatedAt')
const sortDir = ref('desc')
const excludeDone = ref(true)

const filterOptions = reactive({
  projects: [],
  statuses: [],
  assignees: []
})

/** Skip writing URL while applying query params (avoids replace loops). */
let applyingRouteQuery = false

const hasActiveFilters = computed(() =>
  q.value.trim()
  || project.value !== 'all'
  || status.value !== 'all'
  || assignee.value !== 'all'
  || from.value
  || to.value
  || !excludeDone.value
  || sortDir.value !== 'desc'
  || sortBy.value !== 'jiraUpdatedAt'
)

function queryFlag(value, defaultTrue = true) {
  if (value == null || value === '') return defaultTrue
  const s = String(value).toLowerCase()
  if (['0', 'false', 'no'].includes(s)) return false
  if (['1', 'true', 'yes'].includes(s)) return true
  return defaultTrue
}

function applyQueryFromRoute() {
  applyingRouteQuery = true
  const qy = route.query
  q.value = typeof qy.q === 'string' ? qy.q : ''
  project.value = typeof qy.project === 'string' && qy.project ? qy.project : 'all'
  status.value = typeof qy.status === 'string' && qy.status ? qy.status : 'all'
  assignee.value = typeof qy.assignee === 'string' && qy.assignee ? qy.assignee : 'all'
  dateField.value = typeof qy.dateField === 'string' && qy.dateField ? qy.dateField : 'updated'
  from.value = typeof qy.from === 'string' ? qy.from : ''
  to.value = typeof qy.to === 'string' ? qy.to : ''
  sortBy.value = typeof qy.sortBy === 'string' && qy.sortBy ? qy.sortBy : 'jiraUpdatedAt'
  sortDir.value = typeof qy.sortDir === 'string' && qy.sortDir ? qy.sortDir : 'desc'
  excludeDone.value = queryFlag(qy.excludeDone, true)
  const size = Number(qy.size)
  if ([25, 50, 100].includes(size)) pageSize.value = size
  const p = Number(qy.page)
  page.value = Number.isFinite(p) && p >= 0 ? p : 0
  applyingRouteQuery = false
}

function syncQueryToRoute() {
  if (applyingRouteQuery) return
  const query = {}
  if (q.value.trim()) query.q = q.value.trim()
  if (project.value !== 'all') query.project = project.value
  if (status.value !== 'all') query.status = status.value
  if (assignee.value !== 'all') query.assignee = assignee.value
  if (dateField.value !== 'updated') query.dateField = dateField.value
  if (from.value) query.from = from.value
  if (to.value) query.to = to.value
  if (sortBy.value !== 'jiraUpdatedAt') query.sortBy = sortBy.value
  if (sortDir.value !== 'desc') query.sortDir = sortDir.value
  if (!excludeDone.value) query.excludeDone = 'false'
  if (pageSize.value !== 25) query.size = String(pageSize.value)
  if (page.value > 0) query.page = String(page.value)

  const same =
    Object.keys(query).length === Object.keys(route.query).length
    && Object.keys(query).every(k => String(route.query[k] ?? '') === String(query[k]))
  if (!same) {
    router.replace({ query })
  }
}

onMounted(async () => {
  applyQueryFromRoute()
  await loadFilters()
  await loadIssues()
  syncQueryToRoute()
})

watch(
  [project, status, assignee, dateField, from, to, sortBy, sortDir, excludeDone, pageSize],
  () => {
    if (applyingRouteQuery) return
    page.value = 0
    loadIssues()
    loadFilters()
    syncQueryToRoute()
  }
)

watch(page, () => {
  if (applyingRouteQuery) return
  loadIssues()
  syncQueryToRoute()
})

watch(
  () => route.query,
  () => {
    if (applyingRouteQuery) return
    applyQueryFromRoute()
    loadIssues()
    loadFilters()
  }
)

async function loadFilters() {
  try {
    const res = await api.get('/api/jira/filters', {
      params: { excludeDone: excludeDone.value }
    })
    Object.assign(filterOptions, res.data)
  } catch {
    // keep previous options
  }
}

async function loadIssues() {
  loading.value = true
  try {
    const res = await api.get('/api/jira/issues', {
      params: {
        ...filterParams(),
        page: page.value,
        size: pageSize.value
      }
    })
    issues.value = res.data.items || []
    totalElements.value = res.data.totalElements || 0
    totalPages.value = res.data.totalPages || 0
    countsByStatus.value = res.data.countsByStatus || {}
    countsByProject.value = res.data.countsByProject || {}
  } finally {
    loading.value = false
  }
}

function applyFilters() {
  page.value = 0
  loadIssues()
  syncQueryToRoute()
}

function clearFilters() {
  q.value = ''
  project.value = 'all'
  status.value = 'all'
  assignee.value = 'all'
  dateField.value = 'updated'
  from.value = ''
  to.value = ''
  sortBy.value = 'jiraUpdatedAt'
  sortDir.value = 'desc'
  excludeDone.value = true
  page.value = 0
  loadIssues()
  syncQueryToRoute()
}

async function refresh() {
  await Promise.all([loadFilters(), loadIssues()])
}

function filterParams() {
  return {
    q: q.value.trim() || undefined,
    project: project.value === 'all' ? undefined : project.value,
    status: status.value === 'all' ? undefined : status.value,
    assignee: assignee.value === 'all' ? undefined : assignee.value,
    dateField: dateField.value,
    from: from.value || undefined,
    to: to.value || undefined,
    excludeDone: excludeDone.value,
    sortBy: sortBy.value,
    sortDir: sortDir.value
  }
}

async function exportExcel() {
  exporting.value = true
  exportError.value = ''
  try {
    const res = await api.get('/api/jira/issues/export', {
      params: filterParams(),
      responseType: 'blob'
    })
    const disposition = res.headers['content-disposition'] || ''
    const match = /filename="?([^"]+)"?/i.exec(disposition)
    const filename = match?.[1] || `jira-issues-${new Date().toISOString().slice(0, 10)}.xlsx`
    const url = URL.createObjectURL(res.data)
    const a = document.createElement('a')
    a.href = url
    a.download = filename
    document.body.appendChild(a)
    a.click()
    a.remove()
    URL.revokeObjectURL(url)
  } catch (e) {
    let message = e.message || 'Export failed'
    const data = e.response?.data
    if (data instanceof Blob) {
      try {
        const text = await data.text()
        const parsed = JSON.parse(text)
        message = parsed.message || parsed.error || message
      } catch {
        // keep default
      }
    } else if (e.response?.data?.message) {
      message = e.response.data.message
    }
    exportError.value = message
  } finally {
    exporting.value = false
  }
}

async function syncNow() {
  syncing.value = true
  syncMessage.value = ''
  try {
    const res = await api.post('/api/settings/jira/sync')
    syncMessage.value = `Synced ${res.data.synced} issues`
    await refresh()
  } catch (e) {
    syncMessage.value = e.response?.data?.message || e.message || 'Sync failed'
  } finally {
    syncing.value = false
  }
}

function formatDate(iso) {
  if (!iso) return '—'
  return formatDateTime(iso, { month: 'short', day: 'numeric', year: 'numeric' })
}

function truncate(text, max) {
  if (!text) return '—'
  return text.length <= max ? text : text.slice(0, max) + '…'
}

function statusClass(category) {
  const c = (category || '').toLowerCase()
  if (c === 'done') return 'done'
  if (c === 'indeterminate' || c.includes('progress')) return 'progress'
  return 'todo'
}

function isOverdue(issue) {
  if (!issue.dueDate) return false
  if ((issue.statusCategory || '').toLowerCase() === 'done') return false
  return issue.dueDate < new Date().toISOString().slice(0, 10)
}
</script>

<style scoped>
.jira-view { display: flex; flex-direction: column; gap: 1rem; }
.toolbar {
  display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem;
}
.intro { margin: 0; color: var(--muted); flex: 1; min-width: 220px; }
.export-error { margin: 0; color: #b42318; font-size: 0.875rem; }

.filters-bar {
  display: flex; flex-wrap: wrap; gap: 0.65rem; align-items: end;
}
.search-field {
  display: flex; align-items: center; gap: 0.4rem;
  border: 1px solid var(--border); border-radius: 8px;
  padding: 0.35rem 0.6rem; min-width: 220px; flex: 1;
}
.search-field input {
  border: none; outline: none; background: transparent; width: 100%;
}
.filter-field {
  display: flex; flex-direction: column; gap: 0.2rem; font-size: 0.78rem; color: var(--muted);
}
.filter-field select,
.filter-field input[type="date"] {
  border: 1px solid var(--border); border-radius: 8px;
  padding: 0.4rem 0.55rem; background: var(--surface, #fff); color: inherit;
}
.checkbox-field {
  display: inline-flex; align-items: center; gap: 0.35rem;
  font-size: 0.85rem; padding-bottom: 0.35rem;
}
.filter-summary { margin: 0; font-size: 0.9rem; color: var(--muted); }
.sync-msg { color: var(--text); }
.table-wrap { overflow-x: auto; border: 1px solid var(--border); border-radius: 10px; }
.data-table {
  width: 100%; border-collapse: collapse; font-size: 0.9rem;
}
.data-table th,
.data-table td {
  padding: 0.7rem 0.75rem; text-align: left; border-bottom: 1px solid var(--border);
  vertical-align: top;
}
.data-table th {
  font-size: 0.75rem; text-transform: uppercase; letter-spacing: 0.03em; color: var(--muted);
  background: var(--bg);
}
.col-key { white-space: nowrap; }
.project-pill {
  display: inline-block; font-size: 0.7rem; font-weight: 600;
  background: var(--bg); padding: 0.1rem 0.35rem; border-radius: 4px; margin-right: 0.35rem;
}
.col-summary { max-width: 28rem; }
.col-date { white-space: nowrap; color: var(--muted); font-size: 0.85rem; }
.col-date.overdue { color: #b42318; font-weight: 600; }
.status-badge {
  display: inline-block; font-size: 0.75rem; font-weight: 600;
  padding: 0.15rem 0.45rem; border-radius: 999px; background: #eef2f6;
}
.status-badge.todo { background: #eef2f6; }
.status-badge.progress { background: #fff4d6; }
.status-badge.done { background: #dcf5e7; }
.btn-icon {
  display: inline-flex; align-items: center; justify-content: center;
  width: 2rem; height: 2rem; border-radius: 8px; color: inherit; text-decoration: none;
}
.btn-icon:hover { background: var(--bg); }
.empty { text-align: center; color: var(--muted); padding: 2rem !important; }
.pager {
  display: flex; align-items: center; gap: 0.75rem; flex-wrap: wrap;
}
.page-size {
  border: 1px solid var(--border); border-radius: 8px; padding: 0.35rem 0.5rem;
}
.btn-clear {
  border: 1px solid var(--border); background: transparent; border-radius: 8px;
  padding: 0.4rem 0.7rem; cursor: pointer;
}
.loading { padding: 2rem; color: var(--muted); }

@media (max-width: 768px) {
  .data-table thead { display: none; }
  .data-table tr {
    display: block; border-bottom: 1px solid var(--border); padding: 0.75rem;
  }
  .data-table td {
    display: block; border: none; padding: 0.25rem 0;
  }
}
</style>
