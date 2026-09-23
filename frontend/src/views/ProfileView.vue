<template>
  <div class="profile-view">
    <div class="grid">
      <section class="panel">
        <div class="panel-head">
          <h2><i class="ti ti-user-cog"></i> Your preferences</h2>
          <p class="hint">Cached in AI prompts — working style, escalation rules, department routing.</p>
        </div>

        <div v-if="loadingPrefs" class="loading">Loading…</div>
        <form v-else class="prefs-form" @submit.prevent="savePrefs">
          <div class="row-2">
            <label>
              <span>Working hours start</span>
              <input v-model="prefs.workingHoursStart" type="time" />
            </label>
            <label>
              <span>Working hours end</span>
              <input v-model="prefs.workingHoursEnd" type="time" />
            </label>
          </div>
          <label>
            <span>Timezone</span>
            <input v-model="prefs.timezone" placeholder="Asia/Dhaka" />
          </label>
          <label>
            <span>Communication style</span>
            <select v-model="prefs.communicationStyle">
              <option value="professional">Professional</option>
              <option value="direct">Direct</option>
              <option value="warm">Warm</option>
            </select>
          </label>
          <label>
            <span>Internal email domains (comma-separated)</span>
            <input v-model="prefs.internalEmailDomains" placeholder="stardusttelecom.com,cg-bd.com" />
          </label>
          <label>
            <span>Standing instructions</span>
            <textarea v-model="prefs.standingInstructions" rows="4" placeholder="Default rules for AI decisions…" />
          </label>
          <label>
            <span>Escalation rules</span>
            <textarea v-model="prefs.escalationRules" rows="3" />
          </label>
          <label>
            <span>Department routing hints (JSON)</span>
            <textarea v-model="prefs.departmentHandlers" rows="3" />
          </label>
          <div class="actions">
            <button type="submit" class="btn-primary" :disabled="savingPrefs">
              <i class="ti ti-device-floppy"></i> Save preferences
            </button>
          </div>
        </form>
      </section>

      <section class="panel">
        <div class="panel-head unknown-head-row">
          <div>
            <h2><i class="ti ti-user-question"></i> Unknown senders</h2>
            <p class="hint">Auto-links when email, phone, or name matches an existing contact across sources.</p>
          </div>
          <button class="btn-outline" :disabled="syncingUnknown" @click="syncUnknown">
            <i class="ti ti-refresh"></i> {{ syncingUnknown ? 'Syncing…' : 'Sync now' }}
          </button>
        </div>
        <p v-if="syncSummary" class="sync-summary">{{ syncSummary }}</p>

        <div v-if="loadingUnknown" class="loading">Loading…</div>
        <div v-else-if="unknownSenders.length === 0" class="empty">No pending unknown senders.</div>
        <div v-else class="unknown-list">
          <div v-for="u in unknownSenders" :key="u.id" class="unknown-card">
            <div class="unknown-head">
              <span class="source-pill">{{ u.source }}</span>
              <strong>{{ u.displayName || u.identifier }}</strong>
            </div>
            <div class="unknown-id">{{ u.identifier }}</div>
            <div v-if="u.sampleSubject" class="unknown-subject">{{ u.sampleSubject }}</div>
            <div v-if="u.suggestedContactId" class="match-hint suggested">
              Suggested: {{ contactName(u.suggestedContactId) }}
              <span v-if="u.matchConfidence"> ({{ Math.round(u.matchConfidence * 100) }}%)</span>
              <span v-if="u.matchReason" class="match-reason"> — {{ u.matchReason }}</span>
            </div>
            <div v-else-if="u.matchReason" class="match-hint">
              {{ u.matchReason }}
            </div>
            <div class="unknown-actions">
              <ContactSearchSelect
                v-model="classifyContact[u.id]"
                :contacts="sortedContacts"
                placeholder="Search name, role, email…"
                none-label="Link to contact…"
                :show-all-on-focus="true"
              />
              <button
                class="btn-outline"
                :disabled="!classifyContact[u.id]"
                @click="classify(u.id, false)"
              >
                Link{{ classifyContact[u.id] && u.suggestedContactId === classifyContact[u.id] ? ' suggested' : '' }}
              </button>
              <button class="btn-primary" @click="classify(u.id, true)">
                Create contact
              </button>
            </div>
          </div>
        </div>
      </section>
    </div>

    <section class="panel memory-panel">
      <div class="panel-head">
        <h2><i class="ti ti-brain"></i> Contact memory</h2>
        <p class="hint">DB-backed relationship briefs — refreshed weekly from notes/tasks (no API cost).</p>
      </div>
      <ContactSearchSelect
        v-model="selectedContactId"
        :contacts="sortedContacts"
        label="View memory for contact"
        placeholder="Search name, role, email…"
        none-label="Select contact…"
        :show-all-on-focus="true"
        @update:model-value="loadMemory"
      />
      <div v-if="selectedContactId && contactMemory" class="memory-card">
        <div class="memory-stats">
          <span>{{ contactMemory.messageCount }} messages</span>
          <span>{{ contactMemory.highUrgencyCount }} high-urgency</span>
          <span v-if="contactMemory.lastInteractionAt">Last: {{ formatTime(contactMemory.lastInteractionAt) }}</span>
        </div>
        <div v-if="contactMemory.relationshipBrief" class="memory-brief">
          <div class="label">Relationship brief</div>
          <p>{{ contactMemory.relationshipBrief }}</p>
        </div>
        <div v-if="contactMemory.openCommitments" class="memory-brief">
          <div class="label">Open commitments</div>
          <p>{{ contactMemory.openCommitments }}</p>
        </div>
        <button class="btn-outline" :disabled="refreshingMemory" @click="refreshMemory">
          <i class="ti ti-refresh"></i> Refresh from DB
        </button>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import api from '@/api/client'
import { useAssistantStore } from '@/stores/assistantStore'
import { formatDateTime } from '@/utils/datetime'
import ContactSearchSelect from '@/components/ContactSearchSelect.vue'

const store = useAssistantStore()

const loadingPrefs = ref(false)
const savingPrefs = ref(false)
const prefs = reactive({
  workingHoursStart: '09:00',
  workingHoursEnd: '18:00',
  timezone: 'Asia/Dhaka',
  communicationStyle: 'professional',
  internalEmailDomains: '',
  standingInstructions: '',
  escalationRules: '',
  departmentHandlers: ''
})

const loadingUnknown = ref(false)
const syncingUnknown = ref(false)
const syncSummary = ref('')
const unknownSenders = ref([])
const classifyContact = reactive({})

const selectedContactId = ref(null)
const contactMemory = ref(null)
const refreshingMemory = ref(false)

const sortedContacts = computed(() =>
  [...store.contacts].sort((a, b) => (a.name || '').localeCompare(b.name || ''))
)

async function loadPrefs() {
  loadingPrefs.value = true
  try {
    const res = await api.get('/api/profile/preferences')
    Object.assign(prefs, res.data)
  } finally {
    loadingPrefs.value = false
  }
}

async function savePrefs() {
  savingPrefs.value = true
  try {
    await api.put('/api/profile/preferences', { ...prefs })
  } finally {
    savingPrefs.value = false
  }
}

async function loadUnknown() {
  loadingUnknown.value = true
  try {
    const res = await api.get('/api/profile/unknown-senders')
    unknownSenders.value = res.data
    for (const u of res.data) {
      classifyContact[u.id] = u.suggestedContactId || null
    }
  } finally {
    loadingUnknown.value = false
  }
}

function contactName(contactId) {
  const contact = store.contacts.find(c => c.id === contactId)
  return contact?.name || `Contact #${contactId}`
}

async function syncUnknown() {
  syncingUnknown.value = true
  try {
    const res = await api.post('/api/profile/unknown-senders/sync')
    const { autoLinked = 0, suggestionsUpdated = 0, remaining = 0 } = res.data || {}
    syncSummary.value = `Auto-linked ${autoLinked}, updated ${suggestionsUpdated} suggestions — ${remaining} still pending.`
    await loadUnknown()
    if (autoLinked > 0) await store.loadContacts()
  } catch (e) {
    syncSummary.value = e.response?.data?.message || e.message || 'Sync failed'
  } finally {
    syncingUnknown.value = false
  }
}

async function classify(id, createContact) {
  await api.post(`/api/profile/unknown-senders/${id}/classify`, {
    contactId: createContact ? null : classifyContact[id],
    createContact
  })
  await loadUnknown()
  await store.loadContacts()
}

async function loadMemory() {
  if (!selectedContactId.value) {
    contactMemory.value = null
    return
  }
  const res = await api.get(`/api/profile/contacts/${selectedContactId.value}/memory`)
  contactMemory.value = res.data
}

async function refreshMemory() {
  if (!selectedContactId.value) return
  refreshingMemory.value = true
  try {
    const res = await api.post(`/api/profile/contacts/${selectedContactId.value}/memory/refresh`)
    contactMemory.value = res.data
  } finally {
    refreshingMemory.value = false
  }
}

function formatTime(iso) {
  return formatDateTime(iso)
}

onMounted(async () => {
  if (!store.contacts.length) await store.loadContacts()
  await loadPrefs()
  await syncUnknown()
})
</script>

<style scoped>
.profile-view { max-width: 1100px; }
.grid { display: grid; grid-template-columns: 1fr 1fr; gap: 1rem; margin-bottom: 1rem; }
@media (max-width: 900px) { .grid { grid-template-columns: 1fr; } }

.panel {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 1rem 1.1rem;
}
.memory-panel { margin-top: 0; }
.panel-head h2 { margin: 0; font-size: 1rem; display: flex; align-items: center; gap: 0.4rem; }
.unknown-head-row { display: flex; justify-content: space-between; align-items: flex-start; gap: 0.75rem; }
.unknown-head-row .hint { margin-bottom: 0; }
.sync-summary { margin: 0 0 0.75rem; font-size: 0.82rem; color: #166534; background: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 8px; padding: 0.45rem 0.65rem; }
.hint { margin: 0.35rem 0 0.85rem; color: var(--muted); font-size: 0.85rem; }
.match-hint.suggested { color: #1d4ed8; }
.match-reason { color: var(--muted); }

.prefs-form label { display: flex; flex-direction: column; gap: 0.3rem; margin-bottom: 0.75rem; font-size: 0.85rem; }
.prefs-form input, .prefs-form select, .prefs-form textarea {
  padding: 0.5rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit;
}
.row-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 0.65rem; }

.unknown-list { display: flex; flex-direction: column; gap: 0.65rem; max-height: 420px; overflow-y: auto; }
.unknown-card { border: 1px solid var(--border); border-radius: 10px; padding: 0.75rem; background: var(--bg); }
.unknown-head { display: flex; align-items: center; gap: 0.5rem; }
.source-pill { font-size: 0.7rem; padding: 0.15rem 0.45rem; border-radius: 999px; background: var(--surface); border: 1px solid var(--border); }
.unknown-id, .unknown-subject, .match-hint { font-size: 0.82rem; color: var(--muted); margin-top: 0.25rem; }
.unknown-actions { display: flex; gap: 0.4rem; flex-wrap: wrap; margin-top: 0.6rem; align-items: flex-end; }
.unknown-actions :deep(.contact-search-select) { flex: 1; min-width: 200px; }

.memory-panel :deep(.contact-search-select) { max-width: 360px; margin-bottom: 0.75rem; }
.memory-card { border: 1px solid var(--border); border-radius: 10px; padding: 0.85rem; background: var(--bg); }
.memory-stats { display: flex; gap: 0.75rem; flex-wrap: wrap; font-size: 0.8rem; color: var(--muted); margin-bottom: 0.6rem; }
.memory-brief .label { font-size: 0.75rem; color: var(--muted); text-transform: uppercase; margin-bottom: 0.2rem; }
.memory-brief p { margin: 0 0 0.65rem; white-space: pre-wrap; line-height: 1.4; }

.loading, .empty { color: var(--muted); padding: 1rem 0; text-align: center; }
.actions { display: flex; justify-content: flex-end; }
</style>
