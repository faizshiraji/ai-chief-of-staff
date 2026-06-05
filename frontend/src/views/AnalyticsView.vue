<template>
  <div class="analytics-view">
    <div class="toolbar">
      <p class="intro">Aggregated metrics from stored email and WhatsApp messages (MySQL).</p>
      <button class="btn-refresh" :disabled="store.refreshing" @click="store.loadStoredMessages()">
        <i class="ti" :class="store.refreshing ? 'ti-loader animate-spin' : 'ti-refresh'"></i>
        Refresh
      </button>
    </div>

    <div v-if="!store.analytics" class="empty-state">
      <i class="ti ti-chart-bar"></i>
      <p>No analytics yet — messages will appear after email/WhatsApp scanning.</p>
    </div>

    <template v-else>
      <div v-if="store.costStats.dailyLimitUsd || store.costStats.monthlyLimitUsd" class="cost-limit-panel" :class="limitPanelClass">
        <h3><i class="ti ti-alert-triangle"></i> Cost limits</h3>
        <div class="limit-bars">
          <div v-if="store.costStats.dailyLimitUsd" class="limit-row">
            <span>Today ${{ formatCost(store.costStats.todayCostUsd) }} / ${{ store.costStats.dailyLimitUsd }}</span>
            <div class="bar"><div class="fill" :style="{ width: dailyPct + '%' }"></div></div>
            <span class="pct">{{ dailyPct }}%</span>
          </div>
          <div v-if="store.costStats.monthlyLimitUsd" class="limit-row">
            <span>Month ${{ formatCost(store.costStats.monthCostUsd) }} / ${{ store.costStats.monthlyLimitUsd }}</span>
            <div class="bar"><div class="fill" :style="{ width: monthlyPct + '%' }"></div></div>
            <span class="pct">{{ monthlyPct }}%</span>
          </div>
        </div>
        <p class="limit-mode">Enforce: <strong>{{ store.costStats.enforceMode || 'WARN' }}</strong>
          · Alerts at {{ store.costStats.alertThresholdPct ?? 80 }}%</p>
      </div>

      <div class="stats-row">
        <div class="stat-card">
          <span class="stat-label">Total stored</span>
          <span class="stat-val">{{ store.analytics.totalCount }}</span>
        </div>
        <div class="stat-card">
          <span class="stat-label">Email</span>
          <span class="stat-val">{{ store.analytics.emailCount }}</span>
        </div>
        <div class="stat-card">
          <span class="stat-label">WhatsApp</span>
          <span class="stat-val">{{ store.analytics.whatsappCount }}</span>
        </div>
        <div class="stat-card">
          <span class="stat-label">Total AI cost</span>
          <span class="stat-val">${{ formatCost(store.analytics.costMetrics?.totalCostUsd) }}</span>
        </div>
      </div>

      <div class="grid-2">
        <section class="panel">
          <h3><i class="ti ti-alert-triangle"></i> Urgency breakdown</h3>
          <div class="kv-list">
            <div v-for="(count, level) in store.analytics.urgencyBreakdown" :key="level" class="kv-row">
              <span class="kv-key">{{ level }}</span>
              <span class="kv-val">{{ count }}</span>
            </div>
          </div>
        </section>

        <section class="panel">
          <h3><i class="ti ti-star"></i> Sender priority</h3>
          <div class="kv-list">
            <div v-for="(count, p) in store.analytics.senderPriorityBreakdown" :key="p" class="kv-row">
              <span class="kv-key">Priority {{ p }}</span>
              <span class="kv-val">{{ count }}</span>
            </div>
          </div>
        </section>

        <section class="panel">
          <h3><i class="ti ti-coin"></i> Cost & tokens</h3>
          <div class="kv-list">
            <div class="kv-row"><span class="kv-key">Avg cost / message</span><span class="kv-val">${{ formatCost(store.analytics.costMetrics?.avgCostPerMessageUsd) }}</span></div>
            <div class="kv-row"><span class="kv-key">Input tokens</span><span class="kv-val">{{ store.analytics.costMetrics?.totalInputTokens ?? 0 }}</span></div>
            <div class="kv-row"><span class="kv-key">Output tokens</span><span class="kv-val">{{ store.analytics.costMetrics?.totalOutputTokens ?? 0 }}</span></div>
          </div>
        </section>

        <section class="panel">
          <h3><i class="ti ti-calendar-dollar"></i> Daily AI cost</h3>
          <div class="kv-list">
            <div v-for="(cost, day) in store.analytics.costMetrics?.dailyCostUsd || {}" :key="day" class="kv-row">
              <span class="kv-key">{{ day }}</span>
              <span class="kv-val">${{ formatCost(cost) }}</span>
            </div>
            <div v-if="!store.analytics.costMetrics?.dailyCostUsd || Object.keys(store.analytics.costMetrics.dailyCostUsd).length === 0" class="kv-row">
              <span class="kv-key muted">No daily data yet</span>
            </div>
          </div>
        </section>

        <section class="panel">
          <h3><i class="ti ti-clock"></i> Processing latency</h3>
          <div class="kv-list">
            <div class="kv-row"><span class="kv-key">Average</span><span class="kv-val">{{ store.analytics.latencyMetrics?.avgMs ?? 0 }} ms</span></div>
            <div class="kv-row"><span class="kv-key">Min</span><span class="kv-val">{{ store.analytics.latencyMetrics?.minMs ?? 0 }} ms</span></div>
            <div class="kv-row"><span class="kv-key">Max</span><span class="kv-val">{{ store.analytics.latencyMetrics?.maxMs ?? 0 }} ms</span></div>
          </div>
        </section>

        <section class="panel">
          <h3><i class="ti ti-text-size"></i> Text metrics</h3>
          <div class="kv-list">
            <div class="kv-row"><span class="kv-key">Avg word count</span><span class="kv-val">{{ store.analytics.textMetrics?.avgWordCount ?? 0 }}</span></div>
            <div class="kv-row"><span class="kv-key">Avg body length</span><span class="kv-val">{{ store.analytics.textMetrics?.avgBodyLength ?? 0 }}</span></div>
            <div class="kv-row"><span class="kv-key">WhatsApp with media</span><span class="kv-val">{{ store.analytics.textMetrics?.whatsappWithMedia ?? 0 }}</span></div>
          </div>
        </section>

        <section class="panel">
          <h3><i class="ti ti-brain"></i> Model usage</h3>
          <div class="kv-list">
            <div v-for="(count, model) in store.analytics.modelUsage" :key="model" class="kv-row">
              <span class="kv-key">{{ model }}</span>
              <span class="kv-val">{{ count }}</span>
            </div>
          </div>
        </section>
      </div>

      <section class="panel full">
        <h3><i class="ti ti-calendar"></i> Messages by hour of day</h3>
        <div class="bar-chart">
          <div
            v-for="hour in 24"
            :key="hour - 1"
            class="bar-col"
            :title="`${hour - 1}:00 — ${hourCount(hour - 1)} messages`"
          >
            <div class="bar-fill" :style="{ height: barHeight(hour - 1) + '%' }"></div>
            <span class="bar-label">{{ hour - 1 }}</span>
          </div>
        </div>
      </section>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useAssistantStore } from '@/stores/assistantStore'

const store = useAssistantStore()

onMounted(() => store.loadCostSettings())

const dailyPct = computed(() => Math.min(100, store.costStats.dailyPct ?? 0))
const monthlyPct = computed(() => Math.min(100, store.costStats.monthlyPct ?? 0))
const limitPanelClass = computed(() => {
  if (store.costStats.dailyLimitExceeded || store.costStats.monthlyLimitExceeded) return 'exceeded'
  if (dailyPct.value >= (store.costStats.alertThresholdPct ?? 80)) return 'warn'
  return 'ok'
})

const maxHourCount = computed(() => {
  const byHour = store.analytics?.messagesByHour || {}
  return Math.max(1, ...Object.values(byHour).map(Number))
})

function hourCount(hour) {
  return store.analytics?.messagesByHour?.[hour] ?? 0
}

function barHeight(hour) {
  return (hourCount(hour) / maxHourCount.value) * 100
}

function formatCost(val) {
  if (val == null) return '0.0000'
  return parseFloat(val).toFixed(4)
}
</script>

<style scoped>
.toolbar {
  display: flex; align-items: center; justify-content: space-between;
  margin-bottom: 1.25rem; gap: 1rem; flex-wrap: wrap;
}
.intro { margin: 0; color: var(--muted); font-size: 0.9rem; }
.btn-refresh {
  display: flex; align-items: center; gap: 0.35rem;
  padding: 0.45rem 0.85rem; border-radius: 8px;
  border: 1px solid var(--border); background: var(--surface);
  cursor: pointer; font-family: inherit; font-size: 0.85rem;
}
.btn-refresh:disabled { opacity: 0.6; }

.stats-row {
  display: grid; grid-template-columns: repeat(4, 1fr);
  gap: 1rem; margin-bottom: 1.25rem;
}
@media (max-width: 900px) { .stats-row { grid-template-columns: repeat(2, 1fr); } }

.cost-limit-panel {
  background: var(--surface); border: 1px solid var(--border);
  border-radius: 10px; padding: 1rem 1.25rem; margin-bottom: 1.25rem;
}
.cost-limit-panel.warn { border-color: #fcd34d; background: #fffbeb; }
.cost-limit-panel.exceeded { border-color: #fca5a5; background: #fef2f2; }
.cost-limit-panel h3 { margin: 0 0 0.75rem; font-size: 1rem; display: flex; align-items: center; gap: 0.4rem; }
.limit-row { display: grid; grid-template-columns: 1fr 2fr auto; gap: 0.75rem; align-items: center; margin-bottom: 0.5rem; font-size: 0.85rem; }
.bar { height: 8px; background: #e5e7eb; border-radius: 999px; overflow: hidden; }
.bar .fill { height: 100%; background: #4f46e5; border-radius: 999px; }
.cost-limit-panel.warn .bar .fill { background: #d97706; }
.cost-limit-panel.exceeded .bar .fill { background: #dc2626; }
.pct { font-weight: 700; min-width: 2.5rem; text-align: right; }
.limit-mode { margin: 0.5rem 0 0; font-size: 0.8rem; color: var(--muted); }

.stat-card, .panel {
  background: var(--surface); border: 1px solid var(--border);
  border-radius: 10px; padding: 1rem 1.25rem;
}
.stat-label { display: block; font-size: 0.8rem; color: var(--muted); margin-bottom: 0.25rem; }
.stat-val { font-size: 1.35rem; font-weight: 700; }

.grid-2 {
  display: grid; grid-template-columns: repeat(2, 1fr);
  gap: 1rem; margin-bottom: 1rem;
}
@media (max-width: 768px) { .grid-2 { grid-template-columns: 1fr; } }

.panel h3 {
  margin: 0 0 0.75rem; font-size: 0.95rem;
  display: flex; align-items: center; gap: 0.4rem;
}
.panel.full { margin-top: 0; }

.kv-list { display: flex; flex-direction: column; gap: 0.4rem; }
.kv-row { display: flex; justify-content: space-between; font-size: 0.875rem; }
.kv-key { color: var(--muted); }
.kv-val { font-weight: 600; }

.bar-chart {
  display: flex; align-items: flex-end; gap: 4px; height: 120px;
  padding-top: 0.5rem;
}
.bar-col {
  flex: 1; display: flex; flex-direction: column; align-items: center;
  height: 100%; justify-content: flex-end;
}
.bar-fill {
  width: 100%; min-height: 2px; background: var(--accent);
  border-radius: 3px 3px 0 0; transition: height 0.3s;
}
.bar-label { font-size: 0.6rem; color: var(--muted); margin-top: 0.25rem; }

.empty-state {
  text-align: center; padding: 3rem; color: var(--muted);
}
.empty-state i { font-size: 2.5rem; display: block; margin-bottom: 0.75rem; opacity: 0.4; }

@keyframes spin { to { transform: rotate(360deg); } }
.animate-spin { animation: spin 1s linear infinite; display: inline-block; }
</style>
