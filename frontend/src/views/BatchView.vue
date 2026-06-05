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
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '@/api/client'

const running = ref(false)
const limit = ref(50)
const reanalyzeAll = ref(false)
const report = ref(null)
const status = ref(null)

onMounted(loadStatus)

async function loadStatus() {
  const res = await api.get('/api/batch/status')
  status.value = res.data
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

function formatCost(v) {
  return parseFloat(v ?? 0).toFixed(4)
}

function formatTime(iso) {
  if (!iso) return ''
  return new Date(iso).toLocaleTimeString()
}
</script>

<style scoped>
.toolbar { margin-bottom: 1rem; }
.intro { color: var(--muted); margin: 0 0 0.75rem; }
.controls { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: flex-end; }
.controls label span { display: block; font-size: 0.75rem; color: var(--muted); margin-bottom: 0.2rem; }
.controls input[type="number"] {
  width: 80px; border: 1px solid var(--border); border-radius: 8px; padding: 0.45rem;
}
.check { display: flex; align-items: center; gap: 0.4rem; font-size: 0.85rem; }
.status-card, .report {
  background: var(--surface); border: 1px solid var(--border);
  border-radius: 10px; padding: 1rem 1.25rem; margin-bottom: 1rem;
}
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
