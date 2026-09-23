<template>
  <div class="notes-view">
    <div class="toolbar">
      <p class="intro">
        Add meeting notes / instructions. These are used as guidance for AI analysis (tasks, reminders, delegation).
      </p>
      <button class="btn-primary" @click="openCreate">
        <i class="ti ti-plus"></i> Add note
      </button>
    </div>

    <div class="filters-bar">
      <div class="filters-row">
        <label class="search-field">
          <i class="ti ti-search"></i>
          <input v-model="q" type="search" placeholder="Search notes…" />
        </label>
        <div class="filter-contact">
          <ContactSearchSelect
            v-model="filterContactId"
            :contacts="sortedContacts"
            label="Contact"
            placeholder="Search to filter by contact…"
            none-label="All contacts"
            :show-all-on-focus="true"
          />
        </div>
        <button v-if="hasFilters" type="button" class="btn-clear" @click="clearFilters">
          <i class="ti ti-filter-off"></i> Clear
        </button>
      </div>
      <p class="filter-summary">
        Showing <strong>{{ filteredNotes.length }}</strong> notes
      </p>
    </div>

    <div v-if="loading" class="loading">Loading notes…</div>

    <div v-else class="notes-list">
      <div v-for="n in paginatedNotes" :key="n.id" class="note-card">
        <div class="note-head">
          <div class="note-title">
            {{ n.title || 'Note' }}
          </div>
          <div class="note-meta">
            <span v-if="n.contactId" class="pill">
              <i class="ti ti-user"></i> {{ contactName(n.contactId) }}
            </span>
            <span class="pill">
              <i class="ti ti-calendar"></i> {{ formatTime(n.createdAt) }}
            </span>
            <button class="btn-icon" title="Edit note" @click="openEdit(n)">
              <i class="ti ti-edit"></i>
            </button>
            <button class="btn-icon danger" title="Delete note" @click="removeNote(n.id)">
              <i class="ti ti-trash"></i>
            </button>
          </div>
        </div>
        <div class="note-body">{{ n.content }}</div>
      </div>
      <div v-if="filteredNotes.length === 0" class="empty">No notes yet.</div>
    </div>

    <div v-if="!loading && filteredNotes.length > 0" class="pagination-bar">
      <div class="pagination-info">{{ rangeStart }}–{{ rangeEnd }} of {{ filteredNotes.length }}</div>
      <div class="pagination-controls">
        <label class="page-size-field">
          <span>Per page</span>
          <select v-model.number="pageSize">
            <option :value="10">10</option>
            <option :value="25">25</option>
            <option :value="50">50</option>
          </select>
        </label>
        <button class="btn-page" :disabled="page <= 1" @click="page--"><i class="ti ti-chevron-left"></i></button>
        <button v-for="p in visiblePages" :key="p" class="btn-page" :class="{ active: p === page }" @click="page = p">{{ p }}</button>
        <button class="btn-page" :disabled="page >= totalPages" @click="page++"><i class="ti ti-chevron-right"></i></button>
      </div>
    </div>

    <div v-if="showModal" class="modal-backdrop" @click.self="showModal = false">
      <div class="modal">
        <h2>{{ editingId ? 'Edit note' : 'New note' }}</h2>
        <form @submit.prevent="save">
          <ContactSearchSelect
            v-model="form.contactId"
            :contacts="sortedContacts"
            label="Attach to contact (optional)"
            placeholder="Search name, role, email, phone…"
            :show-all-on-focus="true"
          />
          <label><span>Title (optional)</span><input v-model="form.title" placeholder="Meeting with client…" /></label>
          <label>
            <span>Instructions / meeting discussion *</span>
            <textarea v-model="form.content" rows="8" required placeholder="Paste meeting notes and clear next steps…"></textarea>
          </label>
          <div class="modal-actions">
            <button type="button" class="btn-outline" @click="showModal = false">Cancel</button>
            <button type="submit" class="btn-primary">Save</button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import api from '@/api/client'
import { useAssistantStore } from '@/stores/assistantStore'
import { formatDateTime } from '@/utils/datetime'
import ContactSearchSelect from '@/components/ContactSearchSelect.vue'
import { contactOptionLabel } from '@/utils/contactLabels'

const store = useAssistantStore()

const loading = ref(false)
const notes = ref([])

const q = ref('')
const filterContactId = ref(null)

const page = ref(1)
const pageSize = ref(25)
const totalPages = computed(() => Math.max(1, Math.ceil(filteredNotes.value.length / pageSize.value)))

const showModal = ref(false)
const editingId = ref(null)
const form = reactive({
  contactId: null,
  title: '',
  content: ''
})

const sortedContacts = computed(() =>
  [...store.contacts].sort((a, b) => (a.name || '').localeCompare(b.name || ''))
)

const hasFilters = computed(() => q.value.trim() !== '' || filterContactId.value != null)

const filteredNotes = computed(() => {
  const query = q.value.trim().toLowerCase()
  return notes.value.filter(n => {
    if (filterContactId.value != null && n.contactId !== filterContactId.value) return false
    if (!query) return true
    const hay = `${n.title || ''} ${n.content || ''}`.toLowerCase()
    return hay.includes(query)
  })
})

const paginatedNotes = computed(() => {
  const start = (page.value - 1) * pageSize.value
  return filteredNotes.value.slice(start, start + pageSize.value)
})

const rangeStart = computed(() => (filteredNotes.value.length === 0 ? 0 : (page.value - 1) * pageSize.value + 1))
const rangeEnd = computed(() => Math.min(page.value * pageSize.value, filteredNotes.value.length))

const visiblePages = computed(() => {
  const total = totalPages.value
  const current = page.value
  const window = 5
  let start = Math.max(1, current - Math.floor(window / 2))
  let end = Math.min(total, start + window - 1)
  start = Math.max(1, end - window + 1)
  const pages = []
  for (let i = start; i <= end; i++) pages.push(i)
  return pages
})

watch([q, filterContactId, pageSize], () => { page.value = 1 })
watch(filteredNotes, () => { if (page.value > totalPages.value) page.value = totalPages.value })

function clearFilters() {
  q.value = ''
  filterContactId.value = null
}

function contactName(id) {
  const c = store.contacts.find(c => c.id === id)
  return c ? contactOptionLabel(c) : `#${id}`
}

function formatTime(iso) {
  return formatDateTime(iso)
}

function openCreate() {
  editingId.value = null
  form.contactId = null
  form.title = ''
  form.content = ''
  showModal.value = true
}

function openEdit(note) {
  editingId.value = note.id
  form.contactId = note.contactId || null
  form.title = note.title || ''
  form.content = note.content || ''
  showModal.value = true
}

async function load() {
  loading.value = true
  try {
    if (!store.contacts.length) await store.loadContacts()
    const res = await api.get('/api/notes', { params: { limit: 500 } })
    notes.value = res.data
  } finally {
    loading.value = false
  }
}

async function save() {
  const payload = {
    contactId: form.contactId,
    title: form.title || null,
    content: form.content
  }
  if (editingId.value) {
    const res = await api.put(`/api/notes/${editingId.value}`, payload)
    const idx = notes.value.findIndex(n => n.id === editingId.value)
    if (idx >= 0) notes.value[idx] = res.data
  } else {
    const res = await api.post('/api/notes', payload)
    notes.value.unshift(res.data)
  }
  showModal.value = false
  editingId.value = null
}

async function removeNote(id) {
  if (!confirm('Delete this note?')) return
  await api.delete(`/api/notes/${id}`)
  notes.value = notes.value.filter(n => n.id !== id)
}

onMounted(load)
</script>

<style scoped>
.notes-view { max-width: 1000px; }
.toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 1rem; flex-wrap: wrap; gap: 0.75rem; }
.intro { margin: 0; color: var(--muted); font-size: 0.9rem; max-width: 640px; }

.filters-bar {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 0.85rem 1rem;
  margin-bottom: 0.75rem;
}
.filters-row { display: flex; flex-wrap: wrap; gap: 0.65rem; align-items: flex-end; }
.search-field {
  flex: 1 1 220px;
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.45rem 0.65rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--bg);
}
.search-field i { color: var(--muted); font-size: 1rem; }
.search-field input { flex: 1; border: none; background: transparent; font-family: inherit; font-size: 0.875rem; outline: none; }
.filter-field { display: flex; flex-direction: column; gap: 0.25rem; font-size: 0.75rem; color: var(--muted); }
.filter-contact { flex: 0 1 260px; min-width: 200px; }
.btn-clear { background: transparent; border: 1px solid var(--border); color: var(--muted); padding: 0.45rem 0.75rem; font-size: 0.8rem; }
.btn-clear:hover { color: var(--text); background: var(--bg); }
.filter-summary { margin: 0.6rem 0 0; font-size: 0.8rem; color: var(--muted); }

.notes-list { display: flex; flex-direction: column; gap: 0.75rem; }
.note-card { background: var(--surface); border: 1px solid var(--border); border-radius: 12px; padding: 0.85rem 1rem; }
.note-head { display: flex; justify-content: space-between; gap: 0.75rem; align-items: flex-start; }
.note-title { font-weight: 700; }
.note-meta { display: flex; gap: 0.35rem; align-items: center; flex-wrap: wrap; justify-content: flex-end; }
.pill { display: inline-flex; gap: 0.35rem; align-items: center; font-size: 0.75rem; color: var(--muted); border: 1px solid var(--border); background: var(--bg); padding: 0.2rem 0.5rem; border-radius: 999px; }
.note-body { margin-top: 0.55rem; white-space: pre-wrap; line-height: 1.4; }
.btn-icon { background: none; border: none; cursor: pointer; padding: 0.25rem; color: var(--muted); }
.btn-icon.danger:hover { color: #dc2626; }

.pagination-bar { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.75rem; padding: 0.75rem 0; }
.pagination-info { font-size: 0.85rem; color: var(--muted); }
.pagination-controls { display: flex; align-items: center; gap: 0.35rem; flex-wrap: wrap; }
.page-size-field { display: flex; align-items: center; gap: 0.4rem; font-size: 0.8rem; color: var(--muted); margin-right: 0.5rem; }
.page-size-field select { padding: 0.35rem 0.5rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; font-size: 0.85rem; }
.btn-page { min-width: 2rem; height: 2rem; padding: 0 0.5rem; background: var(--surface); border: 1px solid var(--border); color: var(--text); font-size: 0.85rem; }
.btn-page:hover:not(:disabled) { background: var(--bg); }
.btn-page.active { background: var(--accent); border-color: var(--accent); color: #fff; }
.btn-page:disabled { opacity: 0.4; cursor: not-allowed; }

.modal-backdrop { position: fixed; inset: 0; background: rgba(0,0,0,0.4); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { background: #fff; border-radius: 12px; padding: 1.5rem; width: min(520px, 92vw); }
.modal h2 { margin: 0 0 1rem; font-size: 1.1rem; }
.modal label { display: flex; flex-direction: column; gap: 0.3rem; margin-bottom: 0.75rem; font-size: 0.85rem; }
.modal input, .modal select, .modal textarea { padding: 0.5rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; }
.modal textarea { resize: vertical; }
.modal-actions { display: flex; gap: 0.5rem; justify-content: flex-end; margin-top: 1rem; }
.empty, .loading { padding: 2rem; text-align: center; color: var(--muted); }
</style>

