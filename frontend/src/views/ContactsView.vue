<template>
  <div class="contacts-view">
    <div class="toolbar">
      <p class="intro">Manage P1–P4 contacts for AI model routing and delegation.</p>
      <button class="btn-primary" @click="openCreate">
        <i class="ti ti-plus"></i> Add contact
      </button>
    </div>

    <div v-if="!loading" class="filters-bar">
      <div class="filters-row">
        <label class="search-field">
          <i class="ti ti-search"></i>
          <input v-model="search" type="search" placeholder="Search name, email, phone, role…" />
        </label>
        <label class="filter-field">
          <span>Priority</span>
          <select v-model="priorityFilter">
            <option value="all">All priorities</option>
            <option value="1">P1 — Boss / Senior</option>
            <option value="2">P2 — Manager</option>
            <option value="3">P3 — Team / Peer</option>
            <option value="4">P4 — Junior</option>
          </select>
        </label>
        <label class="filter-field">
          <span>Department</span>
          <select v-model="departmentFilter">
            <option value="all">All departments</option>
            <option v-for="d in departments" :key="d" :value="d">{{ d }}</option>
          </select>
        </label>
        <label class="filter-field">
          <span>Relationship</span>
          <select v-model="relationshipFilter">
            <option value="all">All relationships</option>
            <option value="colleague">Colleague</option>
            <option value="boss">Boss</option>
            <option value="team">Team</option>
            <option value="client">Client</option>
            <option value="vendor">Vendor</option>
          </select>
        </label>
        <button v-if="hasActiveFilters" type="button" class="btn-clear" @click="clearFilters">
          <i class="ti ti-filter-off"></i> Clear
        </button>
      </div>
      <p class="filter-summary">
        Showing <strong>{{ filteredContacts.length }}</strong> of <strong>{{ store.contacts.length }}</strong> contacts
      </p>
    </div>

    <div v-if="loading" class="loading">Loading contacts…</div>

    <div v-else class="table-wrap">
      <table class="contacts-table">
        <thead>
          <tr>
            <th class="col-sl">SL</th>
            <th></th>
            <th>Name</th>
            <th>Priority</th>
            <th>Role</th>
            <th>Department</th>
            <th>Email</th>
            <th>Phone</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(c, index) in paginatedContacts" :key="c.id">
            <td class="col-sl">{{ serialNumber(index) }}</td>
            <td>
              <button class="btn-icon star" :class="{ on: c.starred }" title="Star for real-time analysis" @click="toggleStar(c)">
                <i class="ti" :class="c.starred ? 'ti-star-filled' : 'ti-star'"></i>
              </button>
            </td>
            <td>{{ c.name }}</td>
            <td><span class="priority-badge" :class="`p${c.priority}`">P{{ c.priority }}</span></td>
            <td>{{ c.role || '—' }}</td>
            <td>{{ c.tags || '—' }}</td>
            <td>{{ c.email || '—' }}</td>
            <td>{{ c.phone || '—' }}</td>
            <td class="actions">
              <button class="btn-icon" title="Edit" @click="openEdit(c)"><i class="ti ti-edit"></i></button>
              <button class="btn-icon danger" title="Deactivate" @click="removeContact(c.id)"><i class="ti ti-trash"></i></button>
            </td>
          </tr>
        </tbody>
      </table>
      <div v-if="filteredContacts.length === 0" class="empty">
        {{ store.contacts.length === 0 ? 'No contacts yet.' : 'No contacts match your filters.' }}
      </div>
    </div>

    <div v-if="!loading && filteredContacts.length > 0" class="pagination-bar">
      <div class="pagination-info">{{ rangeStart }}–{{ rangeEnd }} of {{ filteredContacts.length }}</div>
      <div class="pagination-controls">
        <label class="page-size-field">
          <span>Per page</span>
          <select v-model.number="pageSize">
            <option :value="10">10</option>
            <option :value="25">25</option>
            <option :value="50">50</option>
            <option :value="100">100</option>
          </select>
        </label>
        <button class="btn-page" :disabled="currentPage <= 1" @click="currentPage--">
          <i class="ti ti-chevron-left"></i>
        </button>
        <button
          v-for="p in visiblePages"
          :key="p"
          class="btn-page"
          :class="{ active: p === currentPage }"
          @click="currentPage = p"
        >{{ p }}</button>
        <button class="btn-page" :disabled="currentPage >= totalPages" @click="currentPage++">
          <i class="ti ti-chevron-right"></i>
        </button>
      </div>
    </div>

    <div v-if="!loading" class="filters-bar bottom">
      <div class="filters-row">
        <label class="search-field">
          <i class="ti ti-search"></i>
          <input v-model="search" type="search" placeholder="Search name, email, phone, role…" />
        </label>
        <label class="filter-field">
          <span>Priority</span>
          <select v-model="priorityFilter">
            <option value="all">All priorities</option>
            <option value="1">P1 — Boss / Senior</option>
            <option value="2">P2 — Manager</option>
            <option value="3">P3 — Team / Peer</option>
            <option value="4">P4 — Junior</option>
          </select>
        </label>
        <label class="filter-field">
          <span>Department</span>
          <select v-model="departmentFilter">
            <option value="all">All departments</option>
            <option v-for="d in departments" :key="d" :value="d">{{ d }}</option>
          </select>
        </label>
        <label class="filter-field">
          <span>Relationship</span>
          <select v-model="relationshipFilter">
            <option value="all">All relationships</option>
            <option value="colleague">Colleague</option>
            <option value="boss">Boss</option>
            <option value="team">Team</option>
            <option value="client">Client</option>
            <option value="vendor">Vendor</option>
          </select>
        </label>
        <button v-if="hasActiveFilters" type="button" class="btn-clear" @click="clearFilters">
          <i class="ti ti-filter-off"></i> Clear
        </button>
      </div>
      <p class="filter-summary">
        Showing <strong>{{ filteredContacts.length }}</strong> of <strong>{{ store.contacts.length }}</strong> contacts
      </p>
    </div>

    <div v-if="showModal" class="modal-backdrop" @click.self="showModal = false">
      <div class="modal">
        <h2>{{ editingId ? 'Edit contact' : 'New contact' }}</h2>
        <form @submit.prevent="saveContact">
          <label><span>Name *</span><input v-model="form.name" required /></label>
          <label><span>Priority (1=boss … 4=junior)</span>
            <select v-model.number="form.priority">
              <option :value="1">P1 — Boss / Senior</option>
              <option :value="2">P2 — Manager / Client</option>
              <option :value="3">P3 — Team / Peer</option>
              <option :value="4">P4 — Junior</option>
            </select>
          </label>
          <label><span>Email</span><input v-model="form.email" type="email" /></label>
          <label><span>Phone (WhatsApp)</span><input v-model="form.phone" placeholder="88017..." /></label>
          <label><span>Role</span><input v-model="form.role" /></label>
          <label><span>Relationship</span><input v-model="form.relationship" placeholder="boss, team, client" /></label>
          <label><span>Tags (comma-separated)</span><input v-model="form.tags" placeholder="finance,pricing,amc" /></label>
          <label class="checkbox-row">
            <input v-model="form.starred" type="checkbox" />
            <span>Starred — real-time AI analysis (bypass batch deferral)</span>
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
import { ref, reactive, computed, watch, onMounted } from 'vue'
import { useAssistantStore } from '@/stores/assistantStore'

const store = useAssistantStore()
const loading = ref(false)
const showModal = ref(false)
const editingId = ref(null)

const search = ref('')
const priorityFilter = ref('all')
const departmentFilter = ref('all')
const relationshipFilter = ref('all')
const currentPage = ref(1)
const pageSize = ref(25)

const form = reactive({
  name: '', email: '', phone: '', priority: 3,
  role: '', relationship: '', tags: '', starred: false
})

const departments = computed(() => {
  const set = new Set()
  for (const c of store.contacts) {
    if (c.tags?.trim()) set.add(c.tags.trim())
  }
  return [...set].sort((a, b) => a.localeCompare(b))
})

const hasActiveFilters = computed(() =>
  search.value.trim() !== ''
  || priorityFilter.value !== 'all'
  || departmentFilter.value !== 'all'
  || relationshipFilter.value !== 'all'
)

const filteredContacts = computed(() => {
  const q = search.value.trim().toLowerCase()
  return store.contacts.filter(c => {
    if (priorityFilter.value !== 'all' && String(c.priority) !== priorityFilter.value) return false
    if (departmentFilter.value !== 'all' && (c.tags || '').trim() !== departmentFilter.value) return false
    if (relationshipFilter.value !== 'all' && (c.relationship || '').toLowerCase() !== relationshipFilter.value) return false
    if (!q) return true
    const haystack = [c.name, c.email, c.phone, c.role, c.tags, c.relationship]
      .filter(Boolean)
      .join(' ')
      .toLowerCase()
    return haystack.includes(q)
  })
})

const totalPages = computed(() => Math.max(1, Math.ceil(filteredContacts.value.length / pageSize.value)))

const paginatedContacts = computed(() => {
  const start = (currentPage.value - 1) * pageSize.value
  return filteredContacts.value.slice(start, start + pageSize.value)
})

const rangeStart = computed(() =>
  filteredContacts.value.length === 0 ? 0 : (currentPage.value - 1) * pageSize.value + 1
)

const rangeEnd = computed(() =>
  Math.min(currentPage.value * pageSize.value, filteredContacts.value.length)
)

const visiblePages = computed(() => {
  const total = totalPages.value
  const current = currentPage.value
  const window = 5
  let start = Math.max(1, current - Math.floor(window / 2))
  let end = Math.min(total, start + window - 1)
  start = Math.max(1, end - window + 1)
  const pages = []
  for (let i = start; i <= end; i++) pages.push(i)
  return pages
})

watch([search, priorityFilter, departmentFilter, relationshipFilter, pageSize], () => {
  currentPage.value = 1
})

watch(filteredContacts, () => {
  if (currentPage.value > totalPages.value) currentPage.value = totalPages.value
})

function serialNumber(index) {
  return (currentPage.value - 1) * pageSize.value + index + 1
}

function clearFilters() {
  search.value = ''
  priorityFilter.value = 'all'
  departmentFilter.value = 'all'
  relationshipFilter.value = 'all'
}

onMounted(async () => {
  loading.value = true
  await store.loadContacts()
  loading.value = false
})

function openCreate() {
  editingId.value = null
  Object.assign(form, { name: '', email: '', phone: '', priority: 3, role: '', relationship: '', tags: '', starred: false })
  showModal.value = true
}

function openEdit(c) {
  editingId.value = c.id
  Object.assign(form, {
    name: c.name, email: c.email || '', phone: c.phone || '',
    priority: c.priority, role: c.role || '', relationship: c.relationship || '', tags: c.tags || '',
    starred: !!c.starred
  })
  showModal.value = true
}

async function saveContact() {
  if (editingId.value) {
    await store.updateContact(editingId.value, { ...form })
  } else {
    await store.createContact({ ...form })
  }
  showModal.value = false
}

async function toggleStar(c) {
  await store.updateContact(c.id, { ...c, starred: !c.starred })
}

async function removeContact(id) {
  if (confirm('Deactivate this contact?')) {
    await store.deleteContact(id)
  }
}
</script>

<style scoped>
.btn-icon.star { color: #d1d5db; }
.btn-icon.star.on { color: #eab308; }
.checkbox-row { display: flex; align-items: center; gap: 0.5rem; margin: 0.5rem 0; }
.contacts-view { max-width: 1200px; }

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 1rem;
  flex-wrap: wrap;
  gap: 0.75rem;
}

.intro { margin: 0; color: var(--muted); font-size: 0.9rem; }

.filters-bar {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  padding: 0.85rem 1rem;
  margin-bottom: 0.75rem;
}

.filters-bar.bottom { margin-top: 0.75rem; margin-bottom: 0; }

.filters-row {
  display: flex;
  flex-wrap: wrap;
  gap: 0.65rem;
  align-items: flex-end;
}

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

.search-field input {
  flex: 1;
  border: none;
  background: transparent;
  font-family: inherit;
  font-size: 0.875rem;
  outline: none;
}

.filter-field {
  display: flex;
  flex-direction: column;
  gap: 0.25rem;
  font-size: 0.75rem;
  color: var(--muted);
}

.filter-field select {
  padding: 0.45rem 0.55rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-family: inherit;
  font-size: 0.85rem;
  background: #fff;
  min-width: 140px;
}

.btn-clear {
  background: transparent;
  border: 1px solid var(--border);
  color: var(--muted);
  padding: 0.45rem 0.75rem;
  font-size: 0.8rem;
}

.btn-clear:hover { color: var(--text); background: var(--bg); }

.filter-summary {
  margin: 0.6rem 0 0;
  font-size: 0.8rem;
  color: var(--muted);
}

.table-wrap {
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  overflow-x: auto;
}

.contacts-table { width: 100%; border-collapse: collapse; font-size: 0.875rem; min-width: 900px; }
.contacts-table th, .contacts-table td { padding: 0.75rem 1rem; text-align: left; border-bottom: 1px solid var(--border); }
.contacts-table th { background: var(--bg); font-weight: 600; color: var(--muted); font-size: 0.75rem; text-transform: uppercase; }
.contacts-table tbody tr:hover { background: #fafafa; }
.col-sl { width: 3rem; text-align: center !important; color: var(--muted); font-variant-numeric: tabular-nums; }

.priority-badge { padding: 0.15rem 0.5rem; border-radius: 999px; font-weight: 700; font-size: 0.75rem; white-space: nowrap; }
.priority-badge.p1 { background: #fecaca; color: #991b1b; }
.priority-badge.p2 { background: #fed7aa; color: #9a3412; }
.priority-badge.p3 { background: #dbeafe; color: #1e40af; }
.priority-badge.p4 { background: #e5e7eb; color: #374151; }

.actions { white-space: nowrap; }
.btn-icon { background: none; border: none; cursor: pointer; padding: 0.25rem; color: var(--muted); }
.btn-icon.danger:hover { color: #dc2626; }

.pagination-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.75rem;
  padding: 0.75rem 0;
}

.pagination-info { font-size: 0.85rem; color: var(--muted); }

.pagination-controls {
  display: flex;
  align-items: center;
  gap: 0.35rem;
  flex-wrap: wrap;
}

.page-size-field {
  display: flex;
  align-items: center;
  gap: 0.4rem;
  font-size: 0.8rem;
  color: var(--muted);
  margin-right: 0.5rem;
}

.page-size-field select {
  padding: 0.35rem 0.5rem;
  border: 1px solid var(--border);
  border-radius: 8px;
  font-family: inherit;
  font-size: 0.85rem;
}

.btn-page {
  min-width: 2rem;
  height: 2rem;
  padding: 0 0.5rem;
  background: var(--surface);
  border: 1px solid var(--border);
  color: var(--text);
  font-size: 0.85rem;
}

.btn-page:hover:not(:disabled) { background: var(--bg); }
.btn-page.active { background: var(--accent); border-color: var(--accent); color: #fff; }
.btn-page:disabled { opacity: 0.4; cursor: not-allowed; }

.modal-backdrop { position: fixed; inset: 0; background: rgba(0,0,0,0.4); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal { background: #fff; border-radius: 12px; padding: 1.5rem; width: min(420px, 92vw); }
.modal h2 { margin: 0 0 1rem; font-size: 1.1rem; }
.modal label { display: flex; flex-direction: column; gap: 0.3rem; margin-bottom: 0.75rem; font-size: 0.85rem; }
.modal input, .modal select { padding: 0.5rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; }
.modal-actions { display: flex; gap: 0.5rem; justify-content: flex-end; margin-top: 1rem; }
.empty, .loading { padding: 2rem; text-align: center; color: var(--muted); }
</style>
