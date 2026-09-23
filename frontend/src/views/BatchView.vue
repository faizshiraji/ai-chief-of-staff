<template>
  <div class="batch-view">
    <div class="toolbar">
      <p class="intro">
        Analyze all pending source data with Claude, refresh contact memories, warm caches, and show every action taken.
      </p>
      <div class="controls">
        <label>
          <span>Max messages</span>
          <input v-model.number="limit" type="number" min="1" max="200" />
        </label>
        <label class="check">
          <input v-model="reanalyzeAll" type="checkbox" />
          <span>Re-analyze already processed</span>
        </label>
        <button class="btn-primary" :disabled="running" @click="runBatch">
          <i class="ti ti-player-play"></i> {{ running ? 'Running…' : 'Run batch' }}
        </button>
      </div>
    </div>

    <div v-if="status" class="status-card">
      <h3>Queue status</h3>
      <p>Deferred queued: <strong>{{ status.deferredQueue?.queued ?? 0 }}</strong>
        · processed: <strong>{{ status.deferredQueue?.processed ?? 0 }}</strong></p>
    </div>

    <div v-if="report" class="report" :class="report.success ? 'ok' : 'err'">
      <h3><i class="ti ti-report-analytics"></i> Batch report — {{ report.batchId }}</h3>
      <p class="summary">{{ report.message }}</p>
      <div class="stats-row">
        <div class="stat"><span>Messages analyzed</span><strong>{{ report.messagesAnalyzed }}</strong></div>
        <div class="stat"><span>Deferred processed</span><strong>{{ report.deferredProcessed }}</strong></div>
        <div class="stat"><span>Memories refreshed</span><strong>{{ report.contactMemoriesRefreshed }}</strong></div>
        <div class="stat"><span>Drafts</span><strong>{{ report.draftsCreated }}</strong></div>
        <div class="stat"><span>Failed</span><strong>{{ report.messagesFailed }}</strong></div>
        <div class="stat"><span>Est. cost</span><strong>${{ formatCost(report.estimatedCostUsd) }}</strong></div>
      </div>

      <div v-if="report.cacheWarmup" class="cache-info">
        <strong>Cache warmup:</strong>
        contact list {{ report.cacheWarmup.contactListChars }} chars,
        user prefs {{ report.cacheWarmup.userPrefsChars }} chars
      </div>

      <h4>Actions taken ({{ report.actions?.length || 0 }})</h4>
      <div class="action-list">
        <div v-for="(a, i) in report.actions" :key="i" class="action-row" :class="a.status?.toLowerCase()">
          <span class="step">{{ a.step }}</span>
          <span class="summary">{{ a.summary }}</span>
          <span v-if="a.detail" class="detail">{{ a.detail }}</span>
        </div>
      </div>

      <h4>Recent audit trail</h4>
      <div class="audit-mini">
        <div v-for="e in report.recentAudit?.slice(0, 20)" :key="e.id" class="audit-row">
          <span class="time">{{ formatTime(e.createdAt) }}</span>
          <span class="type">{{ e.eventType }}</span>
          <span>{{ e.summary }}</span>
        </div>
      </div>
      <RouterLink to="/audit" class="link-audit">View full audit log →</RouterLink>
    </div>

    <div class="admin-card">
      <h3><i class="ti ti-restore"></i> Admin requeue / backlog</h3>
      <p class="intro">
        Dry-run first, then confirm. Requeue enqueues failed analyses for the deferred batch.
        Mark backlog sets old failures to <code>SKIPPED_BACKLOG</code>.
      </p>

      <div class="controls">
        <label>
          <span>Source</span>
          <select v-model="requeueSource">
            <option value="ALL">ALL</option>
            <option value="EMAIL">EMAIL</option>
            <option value="WA">WA</option>
          </select>
        </label>
        <label class="grow">
          <span>Statuses</span>
          <input v-model="requeueStatuses" type="text" placeholder="API_ERROR_400,API_ERROR_429,PARSE_ERROR" />
        </label>
        <label>
          <span>Since days</span>
          <input v-model.number="requeueSinceDays" type="number" min="1" max="365" />
        </label>
        <label>
          <span>Limit</span>
          <input v-model.number="requeueLimit" type="number" min="1" max="200" />
        </label>
        <button class="btn-primary" :disabled="adminBusy" @click="runRequeue">
          <i class="ti ti-reload"></i> {{ adminBusy === 'requeue' ? 'Working…' : 'Requeue (dry-run → confirm)' }}
        </button>
      </div>

      <div class="controls" style="margin-top: 0.75rem">
        <label>
          <span>Older than days</span>
          <input v-model.number="backlogDays" type="number" min="1" max="3650" />
        </label>
        <button class="btn-outline" :disabled="adminBusy" @click="runMarkBacklog">
          <i class="ti ti-archive"></i> {{ adminBusy === 'backlog' ? 'Working…' : 'Mark backlog (dry-run → confirm)' }}
        </button>
      </div>

      <div v-if="adminReport" class="report" :class="adminReport.dryRun ? '' : 'ok'" style="margin-top: 1rem">
        <h3>{{ adminReport.action }} — {{ adminReport.dryRun ? 'dry run' : 'executed' }}</h3>
        <p class="summary">{{ adminReport.message }}</p>
        <div class="stats-row">
          <div class="stat"><span>Matched</span><strong>{{ adminReport.matchedCount }}</strong></div>
          <div class="stat"><span>Affected</span><strong>{{ adminReport.affectedCount }}</strong></div>
          <div class="stat"><span>Est. cost</span><strong>${{ formatCost(adminReport.estimatedCostUsd) }}</strong></div>
        </div>
        <p v-if="adminReport.byStatus" class="cache-info">
          By status:
          <span v-for="(n, k) in adminReport.byStatus" :key="k"> {{ k }}={{ n }}</span>
        </p>
        <p v-if="adminReport.bySource" class="cache-info">
          By source:
          <span v-for="(n, k) in adminReport.bySource" :key="k"> {{ k }}={{ n }}</span>
        </p>
      </div>
    </div>

    <div class="admin-card">
      <h3><i class="ti ti-route"></i> Routing stats</h3>
      <p class="intro">
        Counts per <code>routed_to</code>, LLM cost/day, and SHADOW ML-vs-LLM agreement (when ml_* is filled on LLM paths).
      </p>
      <div class="controls">
        <label>
          <span>Days</span>
          <input v-model.number="routingDays" type="number" min="1" max="365" />
        </label>
        <button class="btn-outline" :disabled="routingBusy" @click="loadRoutingStats">
          <i class="ti ti-refresh"></i> {{ routingBusy ? 'Loading…' : 'Refresh' }}
        </button>
      </div>
      <div v-if="routingStats" class="stats-row" style="margin-top: 0.75rem">
        <div class="stat" v-for="(n, k) in routingStats.totalsByRoutedTo" :key="k">
          <span>{{ k }}</span><strong>{{ n }}</strong>
        </div>
        <div class="stat">
          <span>LLM cost</span><strong>${{ formatCost(routingStats.totalLlmCostUsd) }}</strong>
        </div>
        <div class="stat" v-if="routingStats.agreement">
          <span>Urgency agree</span>
          <strong>{{ pct(routingStats.agreement.urgencyRate) }}% ({{ routingStats.agreement.compared }})</strong>
        </div>
        <div class="stat" v-if="routingStats.agreement">
          <span>Action agree</span>
          <strong>{{ pct(routingStats.agreement.actionRate) }}%</strong>
        </div>
      </div>
      <p v-if="routingError" class="intro" style="color:#b91c1c">{{ routingError }}</p>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '@/api/client'
import { formatTime as formatAppTime } from '@/utils/datetime'

const running = ref(false)
const limit = ref(50)
const reanalyzeAll = ref(false)
const report = ref(null)
const status = ref(null)

const adminBusy = ref(null)
const adminReport = ref(null)
const requeueSource = ref('ALL')
const requeueStatuses = ref('API_ERROR_400,API_ERROR_429,PARSE_ERROR')
const requeueSinceDays = ref(14)
const requeueLimit = ref(20)
const backlogDays = ref(14)
const routingDays = ref(30)
const routingStats = ref(null)
const routingBusy = ref(false)
const routingError = ref(null)

onMounted(() => {
  loadStatus()
  loadRoutingStats()
})

async function loadStatus() {
  const res = await api.get('/api/batch/status')
  status.value = res.data
}

async function loadRoutingStats() {
  routingBusy.value = true
  routingError.value = null
  try {
    const res = await api.get('/api/admin/routing-stats', { params: { days: routingDays.value } })
    routingStats.value = res.data
  } catch (e) {
    routingError.value = e.response?.data?.message || e.message || 'Failed to load routing stats'
  } finally {
    routingBusy.value = false
  }
}

function pct(v) {
  return ((parseFloat(v ?? 0) || 0) * 100).toFixed(1)
}

async function runBatch() {
  running.value = true
  report.value = null
  try {
    const res = await api.post('/api/batch/run', null, {
      params: { limit: limit.value, reanalyzeAll: reanalyzeAll.value },
      timeout: 30 * 60 * 1000
    })
    report.value = res.data
    await loadStatus()
  } catch (e) {
    report.value = {
      success: false,
      message: e.response?.data?.message || e.message || 'Batch failed'
    }
  } finally {
    running.value = false
  }
}

async function runRequeue() {
  adminBusy.value = 'requeue'
  adminReport.value = null
  try {
    const params = {
      source: requeueSource.value,
      statuses: requeueStatuses.value,
      sinceDays: requeueSinceDays.value,
      limit: requeueLimit.value,
      dryRun: true
    }
    const dry = await api.post('/api/admin/requeue', null, { params })
    adminReport.value = dry.data
    const n = dry.data.matchedCount ?? 0
    const cost = formatCost(dry.data.estimatedCostUsd)
    if (n === 0) return
    if (!window.confirm(`Requeue ${n} messages (~$${cost})?`)) return
    const exec = await api.post('/api/admin/requeue', null, {
      params: { ...params, dryRun: false },
      timeout: 5 * 60 * 1000
    })
    adminReport.value = exec.data
    await loadStatus()
  } catch (e) {
    adminReport.value = {
      action: 'requeue',
      dryRun: true,
      message: e.response?.data?.message || e.message || 'Requeue failed',
      matchedCount: 0,
      affectedCount: 0
    }
  } finally {
    adminBusy.value = null
  }
}

async function runMarkBacklog() {
  adminBusy.value = 'backlog'
  adminReport.value = null
  try {
    const params = { olderThanDays: backlogDays.value, dryRun: true }
    const dry = await api.post('/api/admin/mark-backlog', null, { params })
    adminReport.value = dry.data
    const n = dry.data.matchedCount ?? 0
    if (n === 0) return
    if (!window.confirm(`Mark ${n} failed messages as SKIPPED_BACKLOG?`)) return
    const exec = await api.post('/api/admin/mark-backlog', null, {
      params: { ...params, dryRun: false },
      timeout: 10 * 60 * 1000
    })
    adminReport.value = exec.data
  } catch (e) {
    adminReport.value = {
      action: 'mark-backlog',
      dryRun: true,
      message: e.response?.data?.message || e.message || 'Mark backlog failed',
      matchedCount: 0,
      affectedCount: 0
    }
  } finally {
    adminBusy.value = null
  }
}

function formatCost(v) {
  return parseFloat(v ?? 0).toFixed(4)
}

function formatTime(iso) {
  return formatAppTime(iso) || ''
}
</script>

<style scoped>
.toolbar { margin-bottom: 1rem; }
.intro { color: var(--muted); margin: 0 0 0.75rem; }
.controls { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: flex-end; }
.controls label span { display: block; font-size: 0.75rem; color: var(--muted); margin-bottom: 0.2rem; }
.controls input[type="number"],
.controls input[type="text"],
.controls select {
  width: 80px; border: 1px solid var(--border); border-radius: 8px; padding: 0.45rem;
}
.controls label.grow { flex: 1; min-width: 220px; }
.controls label.grow input { width: 100%; }
.check { display: flex; align-items: center; gap: 0.4rem; font-size: 0.85rem; }
.status-card, .report, .admin-card {
  background: var(--surface); border: 1px solid var(--border);
  border-radius: 10px; padding: 1rem 1.25rem; margin-bottom: 1rem;
}
.admin-card h3 { margin: 0 0 0.5rem; display: flex; align-items: center; gap: 0.4rem; }
.report.ok { border-color: #86efac; }
.report.err { border-color: #fca5a5; }
.summary { font-weight: 600; }
.stats-row {
  display: grid; grid-template-columns: repeat(auto-fill, minmax(120px, 1fr));
  gap: 0.75rem; margin: 1rem 0;
}
.stat span { display: block; font-size: 0.75rem; color: var(--muted); }
.stat strong { font-size: 1.2rem; }
.cache-info { font-size: 0.85rem; color: var(--muted); margin-bottom: 1rem; }
.action-list { max-height: 320px; overflow-y: auto; border: 1px solid var(--border); border-radius: 8px; }
.action-row {
  padding: 0.5rem 0.75rem; border-bottom: 1px solid var(--border);
  display: grid; grid-template-columns: 140px 1fr; gap: 0.5rem; font-size: 0.85rem;
}
.action-row.failed { background: #fef2f2; }
.step { font-weight: 700; font-size: 0.7rem; text-transform: uppercase; color: #4338ca; }
.detail { grid-column: 2; color: var(--muted); font-size: 0.8rem; }
.audit-mini { max-height: 240px; overflow-y: auto; font-size: 0.8rem; }
.audit-row { display: grid; grid-template-columns: 70px 130px 1fr; gap: 0.5rem; padding: 0.3rem 0; border-bottom: 1px solid var(--border); }
.type { font-weight: 600; color: var(--muted); }
.link-audit { display: inline-block; margin-top: 0.75rem; font-size: 0.85rem; }
</style>
