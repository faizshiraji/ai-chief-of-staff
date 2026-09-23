<template>
  <div class="outbox-view">
    <div class="toolbar">
      <p class="intro">
        All prepared drafts live here. Edit, then send manually — nothing goes out automatically.
      </p>
      <button class="btn-refresh" :disabled="loading" @click="load">
        <i class="ti ti-refresh"></i> Refresh
      </button>
    </div>

    <div v-if="loading" class="loading">Loading drafts…</div>

    <div v-else class="draft-list">
      <div v-for="d in drafts" :key="d.id" class="draft-card" :class="d.draftType.toLowerCase()">
        <div class="draft-head">
          <span class="type-badge">{{ d.draftType }}</span>
          <span class="status-badge">{{ d.status }}</span>
        </div>
        <h3>{{ d.subject || d.recipientName || 'Draft #' + d.id }}</h3>
        <p class="meta">
          <span v-if="d.recipientName">To: {{ d.recipientName }}</span>
          <span v-if="d.channel"> · {{ d.channel }}</span>
          <span v-if="d.updatedAt"> · {{ formatTime(d.updatedAt) }}</span>
        </p>
        <textarea v-model="edits[d.id]" class="draft-editor" rows="6" />
        <div class="actions">
          <button class="btn-outline" @click="save(d)"><i class="ti ti-device-floppy"></i> Save</button>
          <button
            v-if="d.channel === 'WHATSAPP' && d.status !== 'SENT'"
            class="btn-primary"
            @click="openConfirm(d)"
          >
            <i class="ti ti-send"></i> Send manually
          </button>
          <button v-else-if="d.channel === 'EMAIL'" class="btn-outline" @click="copy(d)">
            <i class="ti ti-copy"></i> Copy for email
          </button>
          <button v-else class="btn-outline" @click="copy(d)"><i class="ti ti-copy"></i> Copy</button>
        </div>
        <p v-if="d.lastError" class="error">{{ d.lastError }}</p>
      </div>
      <div v-if="drafts.length === 0" class="empty">No pending drafts.</div>
    </div>

    <div v-if="confirm.open" class="modal-backdrop" @click.self="confirm.open = false">
      <div class="modal">
        <h2>Confirm manual send</h2>
        <p class="warn">You are sending this yourself. Nothing is automatic.</p>
        <pre class="preview">{{ edits[confirm.draft?.id] }}</pre>
        <div class="modal-actions">
          <button class="btn-outline" @click="confirm.open = false">Cancel</button>
          <button class="btn-primary" @click="send">Yes, send now</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import api from '@/api/client'
import { formatDateTime } from '@/utils/datetime'

const loading = ref(false)
const drafts = ref([])
const edits = reactive({})
const confirm = reactive({ open: false, draft: null })

async function load() {
  loading.value = true
  try {
    const res = await api.get('/api/drafts')
    drafts.value = res.data
    for (const d of res.data) edits[d.id] = d.body
  } finally {
    loading.value = false
  }
}

async function save(d) {
  await api.put(`/api/drafts/${d.id}`, { body: edits[d.id], subject: d.subject })
  await load()
}

function openConfirm(d) {
  confirm.draft = d
  confirm.open = true
}

async function send() {
  const d = confirm.draft
  if (!d) return
  await save(d)
  if (d.taskId) {
    await api.post(`/api/tasks/${d.taskId}/send-delegation/${d.id}`)
  } else {
    await api.post(`/api/drafts/${d.id}/send`)
  }
  confirm.open = false
  await load()
}

function copy(d) {
  navigator.clipboard.writeText(edits[d.id] || d.body)
}

function formatTime(iso) {
  return iso ? formatDateTime(iso) : ''
}

onMounted(load)
</script>

<style scoped>
.outbox-view { max-width: 800px; }
.toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 1rem; flex-wrap: wrap; gap: 0.75rem; }
.intro { margin: 0; color: var(--muted); font-size: 0.9rem; max-width: 520px; }
.draft-list { display: flex; flex-direction: column; gap: 0.75rem; }
.draft-card { background: var(--surface); border: 1px solid var(--border); border-radius: 10px; padding: 1rem; }
.draft-head { display: flex; gap: 0.5rem; margin-bottom: 0.35rem; }
.type-badge, .status-badge { font-size: 0.7rem; font-weight: 700; padding: 0.15rem 0.5rem; border-radius: 999px; background: var(--bg); }
.draft-card h3 { margin: 0 0 0.25rem; font-size: 1rem; }
.meta { font-size: 0.8rem; color: var(--muted); margin: 0 0 0.5rem; }
.draft-editor { width: 100%; padding: 0.55rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; font-size: 0.9rem; }
.actions { display: flex; gap: 0.5rem; margin-top: 0.5rem; flex-wrap: wrap; }
.error { color: #dc2626; font-size: 0.8rem; margin-top: 0.35rem; }
.warn { color: #b45309; }
.preview { background: var(--bg); padding: 0.75rem; border-radius: 8px; white-space: pre-wrap; max-height: 180px; overflow: auto; font-size: 0.85rem; }
.modal-backdrop { position: fixed; inset: 0; background: rgba(0,0,0,0.4); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { background: #fff; border-radius: 12px; padding: 1.25rem; width: min(520px, 92vw); }
.modal-actions { display: flex; gap: 0.5rem; justify-content: flex-end; margin-top: 1rem; }
.empty, .loading { text-align: center; color: var(--muted); padding: 2rem; }
</style>
