<template>
  <div class="register-view">
    <div class="toolbar">
      <p class="intro">
        Living project register built from mail and WhatsApp digests.
        Feature flag is OFF by default — enable <code>project.register.enabled</code> then rebuild.
      </p>
      <div class="controls">
        <label class="check">
          <input v-model="uncertainOnly" type="checkbox" @change="load" />
          <span>Uncertain only</span>
        </label>
        <input v-model="filter" type="search" placeholder="Filter by name…" class="filter" />
        <button class="btn-outline" :disabled="loading" @click="load">
          <i class="ti ti-refresh"></i> Refresh
        </button>
        <button class="btn-primary" :disabled="rebuilding || !status?.enabled" @click="rebuild">
          <i class="ti ti-hammer"></i> {{ rebuilding ? 'Rebuilding…' : 'Rebuild' }}
        </button>
      </div>
      <p class="hint" v-if="status">
        Register {{ status.enabled ? 'ENABLED' : 'DISABLED' }} · {{ status.projectCount ?? 0 }} projects
      </p>
      <p class="hint err" v-if="error">{{ error }}</p>
      <p class="hint ok" v-if="rebuildMsg">{{ rebuildMsg }}</p>
    </div>

    <div class="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Priority</th>
            <th>Project</th>
            <th>Status</th>
            <th>Start</th>
            <th>Last update</th>
            <th>Owner</th>
            <th>Next action</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="p in filtered" :key="p.id" :class="{ uncertain: p.uncertain }">
            <td><span class="pill" :class="priorityClass(p.priority)">{{ p.priority || '—' }}</span></td>
            <td>
              <strong>{{ p.name }}</strong>
              <span v-if="p.uncertain" class="pill warn">uncertain</span>
              <div v-if="p.jiraProjectKey" class="meta">Jira {{ p.jiraProjectKey }}</div>
            </td>
            <td>{{ p.status || '—' }}</td>
            <td>{{ p.startAt || '—' }}</td>
            <td>
              <div>{{ p.lastUpdateAt || '—' }}</div>
              <div class="meta">{{ p.lastUpdate || '' }}</div>
            </td>
            <td>{{ p.ownerName || '—' }}</td>
            <td>{{ p.nextAction || '—' }}</td>
            <td>
              <button class="btn-outline btn-sm" @click="openSources(p)">Sources</button>
            </td>
          </tr>
          <tr v-if="!filtered.length">
            <td colspan="8" class="empty">No projects yet. Enable the flag and run Rebuild.</td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="sourcesProject" class="sources-card">
      <div class="card-header">
        <h3>Sources — {{ sourcesProject }}</h3>
        <button class="btn-outline btn-sm" @click="sourcesProject = null">Close</button>
      </div>
      <div v-for="s in sources" :key="s.id" class="source-row">
        <span class="pill">{{ s.channel }}</span>
        <span class="meta">{{ s.msgCount }} msgs · {{ s.people }}</span>
        <div class="digest">{{ s.digest }}</div>
        <RouterLink class="link" :to="{ path: '/inbox', query: { q: s.subjectNorm || s.people || s.projectHint } }">
          Open inbox search →
        </RouterLink>
      </div>
      <p v-if="!sources.length" class="hint">No conversation digests for this project.</p>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import api from '@/api/client'

const projects = ref([])
const status = ref(null)
const loading = ref(false)
const rebuilding = ref(false)
const uncertainOnly = ref(false)
const filter = ref('')
const error = ref('')
const rebuildMsg = ref('')
const sourcesProject = ref(null)
const sources = ref([])

const filtered = computed(() => {
  const q = filter.value.trim().toLowerCase()
  return projects.value.filter(p => {
    if (!q) return true
    return (p.name || '').toLowerCase().includes(q)
      || (p.aliases || '').toLowerCase().includes(q)
      || (p.jiraProjectKey || '').toLowerCase().includes(q)
  })
})

onMounted(load)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [projRes, statusRes] = await Promise.all([
      api.get('/api/register/projects', { params: uncertainOnly.value ? { uncertain: true } : {} }),
      api.get('/api/register/status')
    ])
    projects.value = projRes.data
    status.value = statusRes.data
  } catch (e) {
    error.value = e.response?.data?.message || e.message || 'Failed to load register'
  } finally {
    loading.value = false
  }
}

async function rebuild() {
  if (!window.confirm('Run project register rebuild (build + label + consolidate)?')) return
  rebuilding.value = true
  rebuildMsg.value = ''
  error.value = ''
  try {
    const res = await api.post('/api/register/rebuild', null, { timeout: 30 * 60 * 1000 })
    rebuildMsg.value = res.data.message || 'Rebuild complete'
    await load()
  } catch (e) {
    error.value = e.response?.data?.message || e.message || 'Rebuild failed'
  } finally {
    rebuilding.value = false
  }
}

async function openSources(p) {
  sourcesProject.value = p.name
  sources.value = []
  try {
    const res = await api.get('/api/register/sources', { params: { project: p.name } })
    sources.value = res.data
  } catch (e) {
    error.value = e.response?.data?.message || e.message || 'Failed to load sources'
  }
}

function priorityClass(p) {
  if (p === 'P1') return 'warn'
  if (p === 'P2') return 'ok'
  return ''
}
</script>

<style scoped>
.register-view { max-width: 1100px; }
.toolbar { margin-bottom: 1rem; }
.intro { color: var(--muted); margin: 0 0 0.75rem; }
.controls { display: flex; flex-wrap: wrap; gap: 0.75rem; align-items: center; }
.filter { border: 1px solid var(--border); border-radius: 8px; padding: 0.45rem 0.7rem; min-width: 180px; }
.check { display: flex; align-items: center; gap: 0.35rem; font-size: 0.85rem; }
.hint { color: var(--muted); font-size: 0.85rem; }
.hint.err { color: #b91c1c; }
.hint.ok { color: #15803d; }
.table-wrap { overflow-x: auto; border: 1px solid var(--border); border-radius: 10px; background: var(--surface); }
table { width: 100%; border-collapse: collapse; font-size: 0.9rem; }
th, td { text-align: left; padding: 0.65rem 0.75rem; border-bottom: 1px solid var(--border); vertical-align: top; }
th { font-size: 0.75rem; text-transform: uppercase; color: var(--muted); }
tr.uncertain { background: #fff7ed; }
.meta { font-size: 0.75rem; color: var(--muted); }
.empty { text-align: center; color: var(--muted); padding: 1.5rem; }
.sources-card {
  margin-top: 1rem; border: 1px solid var(--border); border-radius: 10px;
  background: var(--surface); padding: 1rem 1.25rem;
}
.card-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.75rem; }
.source-row { padding: 0.6rem 0; border-bottom: 1px solid var(--border); }
.digest { margin: 0.35rem 0; font-size: 0.85rem; }
.link { font-size: 0.85rem; }
.btn-sm { padding: 0.25rem 0.55rem; font-size: 0.8rem; }
</style>
