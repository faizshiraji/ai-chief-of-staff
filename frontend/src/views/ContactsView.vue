<template>
  <div class="contacts-view">
    <div class="toolbar">
      <p class="intro">Manage P1–P6 contacts (including vendor &amp; partner) for AI routing and delegation.</p>
      <div class="toolbar-actions">
        <button class="btn-outline" :disabled="repairingPhones" @click="repairWhatsAppPhones">
          <i class="ti ti-phone"></i> Fix WhatsApp phones
        </button>
        <button class="btn-outline" :disabled="loadingDupes" @click="loadDuplicates">
          <i class="ti ti-copy"></i> {{ loadingDupes ? 'Checking…' : 'Suggested merges' }}
        </button>
        <button class="btn-primary" @click="openCreate">
          <i class="ti ti-plus"></i> Add contact
        </button>
      </div>
    </div>

    <div v-if="dupeError" class="hint err">{{ dupeError }}</div>
    <div v-if="duplicates.length" class="dupes-card">
      <div class="dupes-header">
        <h3><i class="ti ti-git-merge"></i> Suggested merges (read-only)</h3>
        <button class="btn-outline btn-sm" @click="duplicates = []">Hide</button>
      </div>
      <p class="hint">Same normalized name — one contact has only email, the other only phone. No automatic merge.</p>
      <div v-for="(pair, i) in duplicates" :key="i" class="dupe-row">
        <div class="dupe-col">
          <strong>#{{ pair.emailOnly?.id }} {{ pair.emailOnly?.name }}</strong>
          <div class="meta">email-only · {{ pair.emailOnly?.email }}</div>
        </div>
        <div class="dupe-arrow"><i class="ti ti-arrows-left-right"></i></div>
        <div class="dupe-col">
          <strong>#{{ pair.phoneOnly?.id }} {{ pair.phoneOnly?.name }}</strong>
          <div class="meta">phone-only · {{ pair.phoneOnly?.phone || pair.phoneOnly?.phones }}</div>
        </div>
      </div>
    </div>
    <p v-else-if="dupesLoaded && !duplicates.length" class="hint">No email/phone-only name pairs found.</p>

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
            <option v-for="p in PRIORITY_OPTIONS" :key="p.value" :value="String(p.value)">{{ p.label }}</option>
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
            <option v-for="r in RELATIONSHIP_OPTIONS" :key="r.value" :value="r.value">{{ r.label }}</option>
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

    <div v-else class="table-wrap responsive-table-wrap">
      <table class="contacts-table responsive-table">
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
            <th>Notes</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(c, index) in paginatedContacts" :key="c.id">
            <td class="col-sl col-check">{{ serialNumber(index) }}</td>
            <td class="col-star col-check">
              <button class="btn-icon star" :class="{ on: c.starred }" title="Star for real-time analysis" @click="toggleStar(c)">
                <i class="ti" :class="c.starred ? 'ti-star-filled' : 'ti-star'"></i>
              </button>
            </td>
            <td data-label="Name">{{ c.name }}</td>
            <td data-label="Priority"><span class="priority-badge" :class="`p${c.priority}`">P{{ c.priority }}</span></td>
            <td data-label="Role">{{ c.role || '—' }}</td>
            <td class="desktop-only-cell" data-label="Department">{{ c.tags || '—' }}</td>
            <td data-label="Email">{{ c.email || '—' }}</td>
            <td class="phone-cell" data-label="Phone">
              <div v-if="displayPhones(c).length" class="phone-list">
                <span v-for="(p, pi) in displayPhones(c)" :key="pi" class="phone-chip" :class="{ primary: pi === 0 }">
                  {{ p }}
                </span>
              </div>
              <span v-else>—</span>
            </td>
            <td class="notes-cell col-check" data-label="Notes">
              <button
                class="btn-icon notes"
                :class="{ on: hasNotes(c) }"
                :title="hasNotes(c) ? 'View / edit notes' : 'Add notes for AI analysis'"
                @click="openNotes(c)"
              >
                <i class="ti ti-notes"></i>
              </button>
            </td>
            <td class="actions col-actions" data-label="Actions">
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
            <option v-for="p in PRIORITY_OPTIONS" :key="p.value" :value="String(p.value)">{{ p.label }}</option>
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
            <option v-for="r in RELATIONSHIP_OPTIONS" :key="r.value" :value="r.value">{{ r.label }}</option>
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
          <label><span>Priority</span>
            <select v-model.number="form.priority">
              <option v-for="p in PRIORITY_OPTIONS" :key="p.value" :value="p.value">{{ p.label }}</option>
            </select>
          </label>
          <label><span>Email</span><input v-model="form.email" type="email" /></label>
          <div class="phone-group">
            <div class="phone-group-head">
              <span>Mobile numbers</span>
              <button type="button" class="btn-add-phone" @click="addPhoneField">
                <i class="ti ti-plus"></i> Add number
              </button>
            </div>
            <div v-for="(num, idx) in form.phoneNumbers" :key="idx" class="phone-row">
              <input
                v-model="form.phoneNumbers[idx]"
                :placeholder="idx === 0 ? 'Primary WhatsApp (+880...)' : 'Additional mobile'"
              />
              <button
                v-if="form.phoneNumbers.length > 1"
                type="button"
                class="btn-icon danger"
                title="Remove number"
                @click="removePhoneField(idx)"
              >
                <i class="ti ti-x"></i>
              </button>
            </div>
            <p class="phone-hint">First number is used as the primary WhatsApp contact.</p>
          </div>
          <label><span>Role</span><input v-model="form.role" /></label>
          <label><span>Relationship</span>
            <select v-model="form.relationship">
              <option value="">— Select —</option>
              <option v-for="r in RELATIONSHIP_OPTIONS" :key="r.value" :value="r.value">{{ r.label }}</option>
            </select>
          </label>
          <label><span>Tags (comma-separated)</span><input v-model="form.tags" placeholder="finance,pricing,amc" /></label>
          <label>
            <span>AI analysis notes</span>
            <textarea
              v-model="form.analysisNotes"
              rows="4"
              placeholder="Context about this person — preferences, responsibilities, how to handle their messages…"
            ></textarea>
          </label>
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

    <div v-if="notesModal.open" class="modal-backdrop" @click.self="notesModal.open = false">
      <div class="modal notes-modal">
        <h2>Notes — {{ notesModal.contact?.name }}</h2>
        <p class="notes-intro">
          Add context about this person. AI uses these notes when analyzing their emails and WhatsApp messages.
        </p>

        <label>
          <span>Profile context</span>
          <textarea
            v-model="notesModal.analysisNotes"
            rows="6"
            placeholder="e.g. Handles AMC renewals. Prefers WhatsApp. Escalate pricing above 50k to P1…"
          ></textarea>
        </label>

        <div class="extra-notes">
          <div class="extra-head">
            <span>Meeting / instruction notes</span>
            <button type="button" class="btn-outline small" @click="showAddNote = !showAddNote">
              <i class="ti ti-plus"></i> Add note
            </button>
          </div>

          <form v-if="showAddNote" class="add-note-form" @submit.prevent="saveExtraNote">
            <input v-model="notesModal.newNoteTitle" placeholder="Title (optional)" />
            <textarea v-model="notesModal.newNoteContent" rows="3" required placeholder="Meeting discussion, follow-ups, instructions…" />
            <button type="submit" class="btn-primary small">Save note</button>
          </form>

          <div v-if="notesModal.loading" class="loading-inline">Loading notes…</div>
          <div v-else-if="notesModal.extraNotes.length" class="note-list">
            <div v-for="n in notesModal.extraNotes" :key="n.id" class="note-item">
              <template v-if="notesModal.editingNoteId === n.id">
                <form class="edit-note-form" @submit.prevent="saveEditedExtraNote">
                  <input v-model="notesModal.editNoteTitle" placeholder="Title (optional)" />
                  <textarea v-model="notesModal.editNoteContent" rows="3" required placeholder="Meeting discussion, follow-ups, instructions…" />
                  <div class="edit-note-actions">
                    <button type="button" class="btn-outline small" @click="cancelEditExtraNote">Cancel</button>
                    <button type="submit" class="btn-primary small">Save</button>
                  </div>
                </form>
              </template>
              <template v-else>
                <div class="note-item-head">
                  <strong>{{ n.title || 'Note' }}</strong>
                  <span>{{ formatNoteTime(n.createdAt) }}</span>
                  <button type="button" class="btn-icon" title="Edit" @click="startEditExtraNote(n)">
                    <i class="ti ti-edit"></i>
                  </button>
                  <button type="button" class="btn-icon danger" title="Delete" @click="removeExtraNote(n.id)">
                    <i class="ti ti-trash"></i>
                  </button>
                </div>
                <p>{{ n.content }}</p>
              </template>
            </div>
          </div>
          <p v-else class="hint">No additional notes yet.</p>
        </div>

        <p v-if="notesModal.error" class="save-error">{{ notesModal.error }}</p>
        <div class="modal-actions">
          <button type="button" class="btn-outline" @click="notesModal.open = false">Close</button>
          <button type="button" class="btn-primary" @click="saveNotes">Save profile context</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from 'vue'
import api from '@/api/client'
import { useAssistantStore } from '@/stores/assistantStore'
import { formatDateTime } from '@/utils/datetime'
import { PRIORITY_OPTIONS, RELATIONSHIP_OPTIONS } from '@/utils/contactLabels'

const store = useAssistantStore()
const loading = ref(false)
const repairingPhones = ref(false)
const loadingDupes = ref(false)
const duplicates = ref([])
const dupesLoaded = ref(false)
const dupeError = ref('')
const showModal = ref(false)
const editingId = ref(null)

const search = ref('')
const priorityFilter = ref('all')
const departmentFilter = ref('all')
const relationshipFilter = ref('all')
const currentPage = ref(1)
const pageSize = ref(25)

const showAddNote = ref(false)

const form = reactive({
  name: '', email: '', phoneNumbers: [''], priority: 3,
  role: '', relationship: '', tags: '', analysisNotes: '', starred: false
})

const notesModal = reactive({
  open: false,
  contact: null,
  analysisNotes: '',
  extraNotes: [],
  newNoteTitle: '',
  newNoteContent: '',
  editingNoteId: null,
  editNoteTitle: '',
  editNoteContent: '',
  loading: false,
  error: ''
})

function looksLikeWhatsAppLid(value) {
  const digits = String(value || '').replace(/\D/g, '')
  return digits.length >= 14
}

function displayPhones(c) {
  let numbers = []
  if (Array.isArray(c.phoneNumbers) && c.phoneNumbers.length) {
    numbers = c.phoneNumbers.filter(Boolean)
  } else {
    if (c.phone) numbers.push(c.phone)
    if (c.phones) {
      for (const entry of c.phones.split(',')) {
        const trimmed = entry.trim()
        if (trimmed && !numbers.includes(trimmed)) numbers.push(trimmed)
      }
    }
  }
  return numbers.filter(n => !looksLikeWhatsAppLid(n))
}

async function repairWhatsAppPhones() {
  repairingPhones.value = true
  try {
    const res = await api.post('/api/messages/repair-whatsapp-phones')
    const { contactsFixed = 0, messagesFixed = 0, unknownSendersFixed = 0 } = res.data || {}
    await store.loadContacts()
    alert(`Fixed ${contactsFixed} contact(s), ${messagesFixed} message(s), ${unknownSendersFixed} unknown sender(s).`)
  } catch (e) {
    alert(e.response?.data?.message || e.message || 'Phone repair failed')
  } finally {
    repairingPhones.value = false
  }
}

async function loadDuplicates() {
  loadingDupes.value = true
  dupeError.value = ''
  try {
    const res = await api.get('/api/contacts/duplicates')
    duplicates.value = res.data || []
    dupesLoaded.value = true
  } catch (e) {
    dupeError.value = e.response?.data?.message || e.message || 'Failed to load duplicates'
  } finally {
    loadingDupes.value = false
  }
}

function addPhoneField() {
  form.phoneNumbers.push('')
}

function removePhoneField(index) {
  form.phoneNumbers.splice(index, 1)
  if (form.phoneNumbers.length === 0) {
    form.phoneNumbers.push('')
  }
}

function buildContactPayload() {
  const phoneNumbers = form.phoneNumbers.map(p => p.trim()).filter(Boolean)
  return {
    name: form.name,
    email: form.email,
    phoneNumbers,
    priority: form.priority,
    role: form.role,
    relationship: form.relationship,
    tags: form.tags,
    analysisNotes: form.analysisNotes || null,
    starred: form.starred
  }
}

function hasNotes(c) {
  return !!(c.analysisNotes?.trim()) || (c.noteCount > 0)
}

function formatNoteTime(iso) {
  return formatDateTime(iso)
}

function cancelEditExtraNote() {
  notesModal.editingNoteId = null
  notesModal.editNoteTitle = ''
  notesModal.editNoteContent = ''
}

function startEditExtraNote(note) {
  notesModal.editingNoteId = note.id
  notesModal.editNoteTitle = note.title || ''
  notesModal.editNoteContent = note.content || ''
  showAddNote.value = false
}

async function saveEditedExtraNote() {
  if (!notesModal.contact || !notesModal.editingNoteId || !notesModal.editNoteContent.trim()) return
  notesModal.error = ''
  try {
    const res = await api.put(`/api/notes/${notesModal.editingNoteId}`, {
      contactId: notesModal.contact.id,
      title: notesModal.editNoteTitle || null,
      content: notesModal.editNoteContent.trim()
    })
    const idx = notesModal.extraNotes.findIndex(n => n.id === notesModal.editingNoteId)
    if (idx >= 0) notesModal.extraNotes[idx] = res.data
    cancelEditExtraNote()
  } catch (err) {
    notesModal.error = err.response?.data?.message || err.message || 'Could not save note.'
  }
}

async function openNotes(c) {
  notesModal.contact = c
  notesModal.analysisNotes = c.analysisNotes || ''
  notesModal.newNoteTitle = ''
  notesModal.newNoteContent = ''
  cancelEditExtraNote()
  notesModal.error = ''
  showAddNote.value = false
  notesModal.open = true
  notesModal.loading = true
  try {
    const res = await api.get('/api/notes', { params: { contactId: c.id, limit: 50 } })
    notesModal.extraNotes = res.data
    c.noteCount = res.data.length
  } finally {
    notesModal.loading = false
  }
}

async function saveNotes() {
  if (!notesModal.contact) return
  notesModal.error = ''
  try {
    const c = notesModal.contact
    await store.updateContact(c.id, {
      name: c.name,
      email: c.email,
      phoneNumbers: displayPhones(c),
      priority: c.priority,
      role: c.role,
      relationship: c.relationship,
      tags: c.tags,
      analysisNotes: notesModal.analysisNotes.trim() || null,
      starred: c.starred
    })
    c.analysisNotes = notesModal.analysisNotes.trim() || null
    notesModal.open = false
  } catch (err) {
    notesModal.error = err.response?.data?.message || err.message || 'Could not save notes.'
  }
}

async function saveExtraNote() {
  if (!notesModal.contact || !notesModal.newNoteContent.trim()) return
  notesModal.error = ''
  try {
    const res = await api.post('/api/notes', {
      contactId: notesModal.contact.id,
      title: notesModal.newNoteTitle || null,
      content: notesModal.newNoteContent.trim()
    })
    notesModal.extraNotes.unshift(res.data)
    notesModal.contact.noteCount = notesModal.extraNotes.length
    notesModal.newNoteTitle = ''
    notesModal.newNoteContent = ''
    showAddNote.value = false
  } catch (err) {
    notesModal.error = err.response?.data?.message || err.message || 'Could not save note.'
  }
}

async function removeExtraNote(id) {
  if (!confirm('Delete this note?')) return
  await api.delete(`/api/notes/${id}`)
  notesModal.extraNotes = notesModal.extraNotes.filter(n => n.id !== id)
  if (notesModal.contact) notesModal.contact.noteCount = notesModal.extraNotes.length
}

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
    const haystack = [c.name, c.email, ...displayPhones(c), c.role, c.tags, c.relationship, c.analysisNotes]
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
  Object.assign(form, { name: '', email: '', phoneNumbers: [''], priority: 3, role: '', relationship: '', tags: '', analysisNotes: '', starred: false })
  showModal.value = true
}

function openEdit(c) {
  editingId.value = c.id
  const phones = displayPhones(c)
  Object.assign(form, {
    name: c.name, email: c.email || '', phoneNumbers: phones.length ? [...phones] : [''],
    priority: c.priority, role: c.role || '', relationship: c.relationship || '', tags: c.tags || '',
    analysisNotes: c.analysisNotes || '', starred: !!c.starred
  })
  showModal.value = true
}

async function saveContact() {
  const payload = buildContactPayload()
  if (editingId.value) {
    await store.updateContact(editingId.value, payload)
  } else {
    await store.createContact(payload)
  }
  showModal.value = false
}

async function toggleStar(c) {
  await store.updateContact(c.id, {
    name: c.name,
    email: c.email,
    phoneNumbers: displayPhones(c),
    priority: c.priority,
    role: c.role,
    relationship: c.relationship,
    tags: c.tags,
    analysisNotes: c.analysisNotes || null,
    starred: !c.starred
  })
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
.btn-icon.notes { color: #d1d5db; }
.btn-icon.notes.on { color: #2563eb; }
.notes-cell { text-align: center; }
.notes-modal { width: min(560px, 92vw); }
.notes-intro { margin: 0 0 0.85rem; color: var(--muted); font-size: 0.85rem; line-height: 1.45; }
.notes-modal textarea { padding: 0.5rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; resize: vertical; }
.extra-notes { margin-top: 1rem; padding-top: 0.85rem; border-top: 1px solid var(--border); }
.extra-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.55rem; font-size: 0.85rem; font-weight: 600; }
.btn-outline.small, .btn-primary.small { padding: 0.35rem 0.65rem; font-size: 0.78rem; }
.add-note-form { display: flex; flex-direction: column; gap: 0.45rem; margin-bottom: 0.75rem; }
.add-note-form input, .add-note-form textarea,
.edit-note-form input, .edit-note-form textarea { padding: 0.45rem 0.6rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; }
.edit-note-form { display: flex; flex-direction: column; gap: 0.45rem; }
.edit-note-actions { display: flex; gap: 0.4rem; justify-content: flex-end; }
.note-list { display: flex; flex-direction: column; gap: 0.5rem; max-height: 220px; overflow-y: auto; }
.note-item { border: 1px solid var(--border); border-radius: 8px; padding: 0.55rem 0.65rem; background: var(--bg); }
.note-item-head { display: flex; align-items: center; gap: 0.5rem; margin-bottom: 0.25rem; font-size: 0.78rem; }
.note-item-head strong { flex: 1; font-size: 0.82rem; }
.note-item-head span { color: var(--muted); }
.note-item p { margin: 0; white-space: pre-wrap; font-size: 0.82rem; line-height: 1.4; }
.hint, .loading-inline { font-size: 0.8rem; color: var(--muted); margin: 0; }
.save-error { margin: 0.5rem 0 0; color: #dc2626; font-size: 0.85rem; }
.checkbox-row { display: flex; align-items: center; gap: 0.5rem; margin: 0.5rem 0; }
.contacts-view { max-width: 1200px; }
.dupes-card {
  border: 1px solid var(--border); border-radius: 10px; background: var(--surface);
  padding: 1rem 1.25rem; margin-bottom: 1rem;
}
.dupes-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 0.5rem; }
.dupes-header h3 { margin: 0; display: flex; align-items: center; gap: 0.4rem; font-size: 1rem; }
.dupe-row {
  display: grid; grid-template-columns: 1fr auto 1fr; gap: 0.75rem; align-items: center;
  padding: 0.65rem 0; border-top: 1px solid var(--border);
}
.dupe-arrow { color: var(--muted); }
.dupe-col .meta { font-size: 0.8rem; color: var(--muted); }
.hint.err { color: #b91c1c; }
.btn-sm { padding: 0.25rem 0.55rem; font-size: 0.8rem; }

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 1rem;
  flex-wrap: wrap;
  gap: 0.75rem;
}

.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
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
.priority-badge.p5 { background: #e9d5ff; color: #6b21a8; }
.priority-badge.p6 { background: #ccfbf1; color: #0f766e; }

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
.modal { background: #fff; border-radius: 12px; padding: 1.5rem; width: min(460px, 92vw); max-height: 90vh; overflow-y: auto; }
.modal textarea { padding: 0.5rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; resize: vertical; }
.modal h2 { margin: 0 0 1rem; font-size: 1.1rem; }
.modal label { display: flex; flex-direction: column; gap: 0.3rem; margin-bottom: 0.75rem; font-size: 0.85rem; }
.modal input, .modal select { padding: 0.5rem 0.65rem; border: 1px solid var(--border); border-radius: 8px; font-family: inherit; }
.modal-actions { display: flex; gap: 0.5rem; justify-content: flex-end; margin-top: 1rem; }
.empty, .loading { padding: 2rem; text-align: center; color: var(--muted); }

.phone-cell { min-width: 10rem; }
.phone-list { display: flex; flex-direction: column; gap: 0.2rem; }
.phone-chip { font-size: 0.8rem; line-height: 1.3; }
.phone-chip.primary { font-weight: 600; }

.phone-group { margin-bottom: 0.75rem; }
.phone-group-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 0.45rem;
  font-size: 0.85rem;
}
.btn-add-phone {
  background: transparent;
  border: 1px solid var(--border);
  color: var(--accent);
  padding: 0.25rem 0.55rem;
  font-size: 0.75rem;
  border-radius: 8px;
  cursor: pointer;
}
.btn-add-phone:hover { background: var(--bg); }
.phone-row { display: flex; gap: 0.35rem; align-items: center; margin-bottom: 0.45rem; }
.phone-row input { flex: 1; }
.phone-hint { margin: 0.15rem 0 0; font-size: 0.75rem; color: var(--muted); }
</style>
